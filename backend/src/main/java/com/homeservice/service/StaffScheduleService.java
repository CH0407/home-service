package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.StaffScheduleRequest;
import com.homeservice.dto.response.StaffScheduleResponse;
import com.homeservice.dto.response.StaffSlotResponse;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffSchedule;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScheduleRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 服务人员排班与可约时段。
 *
 * <p>可约时段不落库：排班窗口按 {@code booking.slot_minutes} 切分后，
 * 再扣除该人员已有进行中订单占用的区间，保证排班调整后时段数据立即生效。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffScheduleService {

    /** 排班与时段占用只看进行中的订单。 */
    private static final List<OrderStatus> ACTIVE_STATUSES =
            List.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED, OrderStatus.IN_SERVICE);
    private static final int MAX_RANGE_DAYS = 60;

    private final StaffScheduleRepository scheduleRepository;
    private final StaffRepository staffRepository;
    private final ServiceOrderRepository orderRepository;
    private final ServiceItemRepository itemRepository;
    private final PlatformConfigService configService;
    private final ServicePricingService pricingService;

    // ------------------------------------------------------------------
    // 服务人员本人排班
    // ------------------------------------------------------------------

    public List<StaffScheduleResponse> listMine(AuthUser operator, LocalDate from, LocalDate to) {
        Staff staff = requireOwnStaff(operator);
        return listForStaff(staff.getId(), from, to);
    }

    @Transactional(rollbackFor = Exception.class)
    public StaffScheduleResponse createMine(AuthUser operator, StaffScheduleRequest request) {
        Staff staff = requireOwnStaff(operator);
        return createForStaff(staff.getId(), request);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMine(AuthUser operator, Long id) {
        Staff staff = requireOwnStaff(operator);
        StaffSchedule schedule = findSchedule(id);
        if (!schedule.getStaffId().equals(staff.getId())) {
            throw new BizException(1003, "无权删除他人的排班", HttpStatus.FORBIDDEN);
        }
        assertNoActiveOrders(schedule);
        scheduleRepository.delete(schedule);
    }

    // ------------------------------------------------------------------
    // 管理员维护
    // ------------------------------------------------------------------

    public List<StaffScheduleResponse> listForStaff(Long staffId, LocalDate from, LocalDate to) {
        Staff staff = requireStaff(staffId);
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(13) : to;
        if (end.isBefore(start)) {
            throw new BizException(10001, "结束日期不能早于开始日期");
        }
        if (start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw new BizException(10001, "单次查询最多 " + MAX_RANGE_DAYS + " 天");
        }
        return scheduleRepository.findByStaffIdAndWorkDateBetweenOrderByWorkDateAscStartTimeAsc(staffId, start, end)
                .stream()
                .map(schedule -> StaffScheduleResponse.from(schedule, staff.getName()))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public StaffScheduleResponse createForStaff(Long staffId, StaffScheduleRequest request) {
        Staff staff = requireStaff(staffId);
        LocalDate today = LocalDate.now();
        int slotMinutes = configService.slotMinutes();
        if (request.workDate().isBefore(today)) {
            throw new BizException(10001, "不能为过去的日期排班");
        }
        if (request.workDate().isAfter(today.plusDays(MAX_RANGE_DAYS))) {
            throw new BizException(10001, "最多只能排 " + MAX_RANGE_DAYS + " 天内的班");
        }
        assertAligned(request.startTime(), slotMinutes, "开始时间");
        assertAligned(request.endTime(), slotMinutes, "结束时间");
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BizException(10001, "结束时间必须晚于开始时间");
        }
        if (scheduleRepository.existsByStaffIdAndWorkDateAndStartTime(staffId,
                request.workDate(), request.startTime())) {
            throw new BizException(10001, "该时间段已有排班");
        }
        boolean overlapped = scheduleRepository
                .findByStaffIdAndWorkDateOrderByStartTimeAsc(staffId, request.workDate()).stream()
                .anyMatch(existing -> request.startTime().isBefore(existing.getEndTime())
                        && existing.getStartTime().isBefore(request.endTime()));
        if (overlapped) {
            throw new BizException(10001, "该时间段与已有排班重叠");
        }

        StaffSchedule schedule = new StaffSchedule();
        schedule.setStaffId(staffId);
        schedule.setWorkDate(request.workDate());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        return StaffScheduleResponse.from(scheduleRepository.save(schedule), staff.getName());
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteForStaff(Long id) {
        StaffSchedule schedule = findSchedule(id);
        assertNoActiveOrders(schedule);
        scheduleRepository.delete(schedule);
    }

    // ------------------------------------------------------------------
    // 公开可约时段
    // ------------------------------------------------------------------

    /** 公开查询某人员某天的可约时段；未公开人员按不存在处理。 */
    public List<StaffSlotResponse> slots(Long staffId, LocalDate date) {
        return slots(staffId, date, null, 1);
    }

    /**
     * 公开查询某人员某天的可约时段。
     *
     * @param itemId 可选：传入服务项目时，只返回能完整容纳该项目时长的开始时间
     */
    public List<StaffSlotResponse> slots(Long staffId, LocalDate date, Long itemId) {
        return slots(staffId, date, itemId, 1);
    }

    public List<StaffSlotResponse> slots(Long staffId, LocalDate date, Long itemId, Integer quantity) {
        Staff staff = requireStaff(staffId);
        if (Boolean.TRUE.equals(staff.getBlockedFlag())
                || staff.getStatus() == StaffStatus.PENDING_REVIEW
                || staff.getStatus() == StaffStatus.REJECTED) {
            throw new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND);
        }
        LocalDate day = date == null ? LocalDate.now() : date;
        if (day.isBefore(LocalDate.now()) || day.isAfter(LocalDate.now().plusDays(configService.advanceDays()))) {
            return List.of();
        }
        List<StaffSchedule> windows = scheduleRepository.findByStaffIdAndWorkDateOrderByStartTimeAsc(staffId, day);
        if (windows.isEmpty()) {
            return List.of();
        }
        int step = configService.slotMinutes();
        int duration = itemDuration(itemId, step, quantity == null ? 1 : quantity);
        List<LocalDateTime[]> occupied = occupiedIntervals(staffId, day, step);
        List<StaffSlotResponse> slots = new ArrayList<>();
        // 与下单校验口径一致：距现在不足最晚提前量的时段直接标记为不可约
        LocalDateTime earliest = LocalDateTime.now().plusMinutes(configService.minLeadMinutes());
        for (StaffSchedule window : windows) {
            LocalDateTime cursor = LocalDateTime.of(day, window.getStartTime());
            LocalDateTime windowEnd = LocalDateTime.of(day, window.getEndTime());
            while (!cursor.plusMinutes(duration).isAfter(windowEnd)) {
                LocalDateTime slotStart = cursor;
                LocalDateTime serviceEnd = cursor.plusMinutes(duration);
                boolean free = !slotStart.isBefore(earliest) && occupied.stream()
                        .noneMatch(range -> slotStart.isBefore(range[1]) && range[0].isBefore(serviceEnd));
                slots.add(new StaffSlotResponse(slotStart, serviceEnd, free));
                cursor = cursor.plusMinutes(step);
            }
        }
        return slots;
    }

    /**
     * 客户下单/改约校验：所选时段必须落在该人员当天的排班窗口内，且与该人员已有订单不重叠。
     */
    public void validateBooking(Long staffId, LocalDateTime startAt, LocalDateTime endAt) {
        validateBooking(staffId, startAt, endAt, null, false);
    }

    /** 改约时排除订单自身，避免把自己的订单判成冲突；仍要求落在排班窗口内。 */
    public void validateBooking(Long staffId, LocalDateTime startAt, LocalDateTime endAt, Long excludeOrderId) {
        validateBooking(staffId, startAt, endAt, excludeOrderId, false);
    }

    /** 管理员改派可对未排班人员派单（兼容存量人员），客户自助预约不允许绕过排班。 */
    public void validateBookingForAdmin(Long staffId, LocalDateTime startAt, LocalDateTime endAt, Long excludeOrderId) {
        validateBooking(staffId, startAt, endAt, excludeOrderId, true);
    }

    public void validateBooking(Long staffId, LocalDateTime startAt, LocalDateTime endAt, Long excludeOrderId,
                                boolean allowUnscheduled) {
        if (staffId == null || startAt == null) {
            return;
        }
        int step = configService.slotMinutes();
        LocalDateTime rawEnd = endAt == null ? startAt.plusMinutes(step) : endAt;
        final LocalDateTime end = rawEnd.isAfter(startAt) ? rawEnd : startAt.plusMinutes(step);
        List<StaffSchedule> windows = scheduleRepository
                .findByStaffIdAndWorkDateOrderByStartTimeAsc(staffId, startAt.toLocalDate());
        if (windows.isEmpty()) {
            if (!allowUnscheduled) {
                throw new BizException(80002, "该服务人员当日未排班，请选择其他日期或服务人员", HttpStatus.CONFLICT);
            }
        } else {
            LocalTime startTime = startAt.toLocalTime();
            // 预约开始时间必须落在当天某个排班窗口内；服务时长允许跨出窗口（如延时服务）
            boolean covered = windows.stream()
                    .anyMatch(window -> !startTime.isBefore(window.getStartTime())
                            && startTime.isBefore(window.getEndTime()));
            if (!covered) {
                throw new BizException(80002, "所选时段不在该服务人员的可约时间内，请重新选择", HttpStatus.CONFLICT);
            }
        }
        List<ServiceOrder> others = orderRepository
                .findByStaffIdAndStatusInAndServiceStartAtBetween(staffId, ACTIVE_STATUSES,
                        startAt.toLocalDate().minusDays(1).atStartOfDay(),
                        startAt.toLocalDate().plusDays(2).atStartOfDay()).stream()
                .filter(order -> excludeOrderId == null || !order.getId().equals(excludeOrderId))
                .toList();
        boolean conflict = others.stream().anyMatch(order -> {
            LocalDateTime otherStart = order.getServiceStartAt();
            LocalDateTime otherEnd = order.getServiceEndAt() == null
                    ? otherStart.plusMinutes(step) : order.getServiceEndAt();
            return startAt.isBefore(otherEnd) && otherStart.isBefore(end);
        });
        if (conflict) {
            throw new BizException(80002, "该服务人员此时段已被占用，请选择其他时段", HttpStatus.CONFLICT);
        }
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 当天该人员已有订单占用的区间；跨天订单向前多取一天。 */
    private List<LocalDateTime[]> occupiedIntervals(Long staffId, LocalDate day, int step) {
        LocalDateTime from = day.minusDays(1).atStartOfDay();
        LocalDateTime to = day.plusDays(2).atStartOfDay();
        List<ServiceOrder> orders = orderRepository
                .findByStaffIdAndStatusInAndServiceStartAtBetween(staffId, ACTIVE_STATUSES, from, to);
        List<LocalDateTime[]> ranges = new ArrayList<>(orders.size());
        for (ServiceOrder order : orders) {
            LocalDateTime start = order.getServiceStartAt();
            if (start == null) {
                continue;
            }
            LocalDateTime end = order.getServiceEndAt() == null ? start.plusMinutes(step) : order.getServiceEndAt();
            ranges.add(new LocalDateTime[]{start, end});
        }
        return ranges;
    }

    private void assertAligned(LocalTime time, int slotMinutes, String label) {
        if (time.getSecond() != 0 || time.getNano() != 0 || time.getMinute() % slotMinutes != 0) {
            throw new BizException(10001, label + "需按 " + slotMinutes + " 分钟对齐");
        }
    }

    /** 服务项目时长；未指定项目或未配置时长时按一个时段计。 */
    private int itemDuration(Long itemId, int step, int quantity) {
        if (itemId == null) {
            return step;
        }
        return itemRepository.findById(itemId)
                .map(item -> pricingService.calculate(item, quantity).durationMinutes())
                .orElse(step);
    }

    private StaffSchedule findSchedule(Long id) {
        return scheduleRepository.findById(id)
                .orElseThrow(() -> new BizException(40400, "排班不存在", HttpStatus.NOT_FOUND));
    }

    /** 已有待确认、已确认或服务中订单时，排班不能直接删除。 */
    private void assertNoActiveOrders(StaffSchedule schedule) {
        LocalDateTime start = LocalDateTime.of(schedule.getWorkDate(), schedule.getStartTime());
        LocalDateTime end = LocalDateTime.of(schedule.getWorkDate(), schedule.getEndTime());
        boolean occupied = orderRepository.findByStaffIdAndStatusInAndServiceStartAtBetween(
                        schedule.getStaffId(), ACTIVE_STATUSES,
                        schedule.getWorkDate().minusDays(1).atStartOfDay(),
                        schedule.getWorkDate().plusDays(2).atStartOfDay())
                .stream()
                .anyMatch(order -> {
                    LocalDateTime orderStart = order.getServiceStartAt();
                    LocalDateTime orderEnd = order.getServiceEndAt() == null
                            ? orderStart.plusMinutes(configService.slotMinutes()) : order.getServiceEndAt();
                    return orderStart.isBefore(end) && start.isBefore(orderEnd);
                });
        if (occupied) {
            throw new BizException(80002, "该排班已有在途订单，请先改约、取消或处理人员异常",
                    HttpStatus.CONFLICT);
        }
    }

    private Staff requireStaff(Long staffId) {
        return staffRepository.findById(staffId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    private Staff requireOwnStaff(AuthUser operator) {
        return staffRepository.findByUserId(operator.id())
                .orElseThrow(() -> new BizException(70001, "服务人员档案不存在", HttpStatus.NOT_FOUND));
    }
}
