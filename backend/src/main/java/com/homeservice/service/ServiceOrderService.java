package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.OrderCreateRequest;
import com.homeservice.dto.response.CancelQuoteResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.entity.OrderOperationLog;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderAction;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.OrderOperationLogRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.OrderRefundRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.repository.UserAddressRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ItemStatusMachine.StaffAction;
import com.homeservice.service.ServiceOrderStatusMachine.Action;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/** 订单：创建、查询与状态机流转。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceOrderService {

    private static final Logger log = LoggerFactory.getLogger(ServiceOrderService.class);

    private static final DateTimeFormatter ORDER_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    /** 进行中订单：同一客户对同一项目不允许重复。 */
    private static final Set<OrderStatus> ACTIVE_STATUSES =
            Set.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED);
    private static final long CONFIRM_TIMEOUT_HOURS = 48;
    /** EX-09 在途订单上限，具体数值待产品确认，先按 10 单兜底。 */
    private static final int MAX_ACTIVE_ORDERS_PER_USER = 10;
    /** 取消费：当前文档未确定费率，统一按 0 元执行，规则由取消试算接口对外展示。 */
    private static final int CANCEL_FEE_FEN = 0;
    private static final String CANCEL_RULE =
            "待确认订单取消不收费；已确认且服务未开始时取消不收费；服务开始后不可取消。";
    private static final int TIMEOUT_BATCH_SIZE = 200;
    private static final String TIMEOUT_CANCEL_REASON = "超过 48 小时未确认，系统自动取消";

    private final ServiceOrderRepository orderRepository;
    private final ServiceItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final SysUserRepository userRepository;
    private final UserAddressRepository addressRepository;
    private final OrderOperationLogRepository operationLogRepository;
    private final OrderPaymentRepository paymentRepository;
    private final OrderRefundRepository refundRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final StaffScoreService staffScoreService;
    private final ItemStatusMachine statusMachine;
    private final ServiceOrderStatusMachine orderStatusMachine;

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse create(AuthUser operator, OrderCreateRequest request) {
        if (isAdmin(operator)) {
            throw new BizException(1003, "管理员与超级管理员不参与交易", HttpStatus.FORBIDDEN);
        }
        Long userId = operator.id();
        // 锁定客户行，串行化同一客户的重复单与时段冲突判断，避免先查后插竞态。
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BizException(40400, "账号不存在", HttpStatus.NOT_FOUND));

        ServiceItem item = itemRepository.findById(request.itemId())
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(80004, "服务项目已下架", HttpStatus.CONFLICT);
        }
        Staff staff = request.staffId() == null ? null : requireBookableStaff(request.staffId());
        if (staff != null && staff.getUserId().equals(userId)) {
            throw new BizException(1003, "不能同时作为订单客户与服务人员", HttpStatus.FORBIDDEN);
        }
        if (orderRepository.existsByUserIdAndItemIdAndStatusIn(userId, item.getId(), ACTIVE_STATUSES)) {
            throw new BizException(80002, "该服务项目已有进行中的订单，请勿重复下单", HttpStatus.CONFLICT);
        }
        List<ServiceOrder> activeOrders = orderRepository.findByUserIdAndStatusIn(userId, ACTIVE_STATUSES);
        if (activeOrders.size() >= MAX_ACTIVE_ORDERS_PER_USER) {
            throw new BizException(80002, "在途订单数量已达上限，请先完成或取消已有订单", HttpStatus.CONFLICT);
        }
        assertNoTimeConflict(activeOrders, request.serviceStartAt(), endTime(item, request.serviceStartAt()));
        if (request.addressId() != null) {
            addressRepository.findByIdAndUserId(request.addressId(), userId)
                    .orElseThrow(() -> new BizException(40400, "地址不存在", HttpStatus.NOT_FOUND));
        }

        ServiceOrder order = new ServiceOrder();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setItemId(item.getId());
        order.setStaffId(staff == null ? null : staff.getId());
        order.setAddressId(request.addressId());
        order.setContactName(request.contactName().trim());
        order.setContactPhone(request.contactPhone().trim());
        order.setAddressText(request.addressText().trim());
        order.setItemNameSnapshot(item.getName());
        order.setUnitPriceFen(item.getPriceFen());
        order.setQuantity(request.quantity());
        order.setTotalAmountFen((long) item.getPriceFen() * request.quantity());
        order.setStatus(OrderStatus.PENDING_CONFIRM);
        order.setServiceStartAt(request.serviceStartAt());
        order.setServiceEndAt(endTime(item, request.serviceStartAt()));
        order.setCancelFeeFen(0);
        order.setRefundedFen(0L);
        order.setRemark(request.remark());

        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CREATE, null, OrderStatus.PENDING_CONFIRM,
                OperatorType.USER, userId, null);
        return OrderResponse.from(saved, staff == null ? null : staff.getName());
    }

    /**
     * 我的订单：客户按 user_id，服务人员按 staff_id（且 staff.user_id = 当前账号）。
     *
     * @param side customer / staff，缺省为 customer
     */
    public PageResult<OrderResponse> listMine(AuthUser operator, String side, OrderStatus status, String keyword,
                                              Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        String normalized = side == null || side.isBlank() ? "customer" : side.trim().toLowerCase();
        if ("staff".equals(normalized)) {
            Staff staff = requireOwnStaff(operator);
            return toPageResult(orderRepository.searchByStaff(staff.getId(), status,
                    blankToNull(keyword), pageable));
        }
        if (!"customer".equals(normalized)) {
            throw new BizException(10001, "订单视角仅支持 customer 或 staff");
        }
        return toPageResult(orderRepository.searchByUser(operator.id(), status,
                blankToNull(keyword), pageable));
    }

    public PageResult<OrderResponse> listAll(OrderStatus status, String keyword, LocalDateTime start, LocalDateTime end,
                                             Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        return toPageResult(orderRepository.searchAll(status, blankToNull(keyword), start, end, pageable));
    }

    /** 订单详情：客户本人、被指派服务人员、管理员可查看，否则 80005。 */
    public OrderResponse getMine(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        requireDetailAccess(operator, order);
        return OrderResponse.from(order, staffName(order.getStaffId()));
    }

    public OrderResponse getAdmin(Long id) {
        ServiceOrder order = findOrder(id);
        return OrderResponse.from(order, staffName(order.getStaffId()));
    }

    /** 取消试算：返回是否可取消、取消费、预计退款与规则说明。 */
    public CancelQuoteResponse quoteCancel(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        requireCustomerOrAdmin(operator, order);
        return quote(order);
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse confirm(AuthUser operator, Long id) {
        // 先锁订单行，再锁服务项目：同一订单的重复确认串行化，避免乐观锁覆盖。
        ServiceOrder order = findOrderForUpdate(id);
        requireStaffOrAdmin(operator, order);
        if (order.getStaffId() == null) {
            throw new BizException(80002, "订单未指派服务人员，无法确认接单", HttpStatus.CONFLICT);
        }
        // 对服务项目加悲观锁，串行化同一项目的接单与时段占用判断。
        itemRepository.findByIdForUpdate(order.getItemId())
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));

        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.CONFIRM));
        order.setAcceptedAt(LocalDateTime.now());
        flushGuardingSlot(order);
        Staff staff = occupyStaff(order.getStaffId());
        cancelCompetingPendingOrders(order);
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CONFIRM, from, OrderStatus.CONFIRMED,
                operatorType(operator), operator.id(), null);
        log.info("order confirmed: orderId={}, orderNo={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), operator.id());
        notificationService.send(saved.getUserId(), "订单已确认",
                "订单 " + saved.getOrderNo() + " 已确认，请按时在家等候。", NotificationType.ORDER);
        return OrderResponse.from(saved, staff == null ? null : staff.getName());
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse reject(AuthUser operator, Long id, String reason) {
        ServiceOrder order = findOrderForUpdate(id);
        requireStaffOrAdmin(operator, order);
        String trimmed = reason == null ? null : reason.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            throw new BizException(10001, "拒绝理由不能为空");
        }
        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.REJECT));
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledBy(operatorType(operator));
        order.setCancelReason(trimmed);
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.REJECT, from, OrderStatus.REJECTED,
                operatorType(operator), operator.id(), trimmed);
        log.info("order rejected: orderId={}, orderNo={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), operator.id());
        notificationService.send(saved.getUserId(), "订单已拒绝",
                "订单 " + saved.getOrderNo() + " 已被拒绝：" + trimmed, NotificationType.ORDER);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse cancel(AuthUser operator, Long id, String reason) {
        ServiceOrder order = findOrderForUpdate(id);
        requireCustomerOrAdmin(operator, order);
        CancelQuoteResponse quote = quote(order);
        if (!quote.cancellable()) {
            throw new BizException(80002, quote.rule(), HttpStatus.CONFLICT);
        }
        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.CANCEL));
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledBy(operatorType(operator));
        order.setCancelReason(reason == null ? null : reason.trim());
        order.setCancelFeeFen(quote.cancelFeeFen());
        // 只有已确认订单才占用了服务人员；取消后若该人员没有其他已确认订单则释放。
        if (from == OrderStatus.CONFIRMED) {
            releaseStaff(order.getId(), order.getStaffId());
        }
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CANCEL, from, OrderStatus.CANCELLED,
                operatorType(operator), operator.id(), saved.getCancelReason());
        log.info("order cancelled: orderId={}, orderNo={}, from={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), from, operator.id());
        notificationService.send(saved.getUserId(), "订单已取消",
                "订单 " + saved.getOrderNo() + " 已取消。", NotificationType.ORDER);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse complete(AuthUser operator, Long id) {
        ServiceOrder order = findOrderForUpdate(id);
        requireAccess(operator, order);
        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.COMPLETE));
        order.setCompletedAt(LocalDateTime.now());
        if (order.getStaffId() != null) {
            Staff staff = staffRepository.findById(order.getStaffId()).orElse(null);
            if (staff != null) {
                boolean hasOtherConfirmed = orderRepository.existsByStaffIdAndStatusAndIdNot(
                        staff.getId(), OrderStatus.CONFIRMED, order.getId());
                if (!hasOtherConfirmed && staff.getStatus() == StaffStatus.BOOKED) {
                    staff.setStatus(statusMachine.link(staff.getStatus(), StaffAction.SOLD));
                }
                staff.setServedCount(staff.getServedCount() + 1);
                staffRepository.save(staff);
            }
        }
        itemRepository.incrementSalesCount(order.getItemId());
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.COMPLETE, from, OrderStatus.COMPLETED,
                operatorType(operator), operator.id(), null);
        log.info("order completed: orderId={}, orderNo={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), operator.id());
        notificationService.send(saved.getUserId(), "订单已完成",
                "订单 " + saved.getOrderNo() + " 已完成，感谢使用。", NotificationType.ORDER);
        // 订单完成影响成交数与取消率，触发对应服务人员评分重算。
        if (saved.getStaffId() != null) {
            staffRepository.findById(saved.getStaffId())
                    .ifPresent(staff -> staffScoreService.recalculate(staff.getUserId(), "订单完成重算"));
        }
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    /** 定时任务调用：取消超过 48 小时仍未确认的订单。 */
    @Transactional(rollbackFor = Exception.class)
    public int cancelTimedOutOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(CONFIRM_TIMEOUT_HOURS);
        List<ServiceOrder> expired = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING_CONFIRM, deadline, PageRequest.of(0, TIMEOUT_BATCH_SIZE));
        int cancelled = 0;
        for (ServiceOrder candidate : expired) {
            // 条件更新保证多实例、并发确认下同一订单只会被取消一次。
            int updated = orderRepository.cancelIfPending(candidate.getId(),
                    OrderStatus.CANCELLED, OrderStatus.PENDING_CONFIRM,
                    LocalDateTime.now(), OperatorType.SYSTEM, TIMEOUT_CANCEL_REASON);
            if (updated == 0) {
                continue;
            }
            writeLog(candidate, OrderAction.CANCEL, OrderStatus.PENDING_CONFIRM, OrderStatus.CANCELLED,
                    OperatorType.SYSTEM, null, TIMEOUT_CANCEL_REASON);
            notificationService.send(candidate.getUserId(), "订单已自动取消",
                    "订单 " + candidate.getOrderNo() + " 超过 48 小时未确认，已自动取消。", NotificationType.ORDER);
            cancelled++;
        }
        return cancelled;
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse reschedule(AuthUser operator, Long id, LocalDateTime newStart) {
        ServiceOrder order = findOrderForUpdate(id);
        requireOwner(order, operator.id());
        if (!ACTIVE_STATUSES.contains(order.getStatus()) || !order.getServiceStartAt().isAfter(LocalDateTime.now())) {
            throw statusError();
        }
        LocalDateTime oldStart = order.getServiceStartAt();
        ServiceItem item = itemRepository.findById(order.getItemId()).orElse(null);
        // 与创建订单口径一致：改约后的时间不能与该客户其他进行中订单重叠
        List<ServiceOrder> otherActiveOrders = orderRepository
                .findByUserIdAndStatusIn(order.getUserId(), ACTIVE_STATUSES).stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .toList();
        assertNoTimeConflict(otherActiveOrders, newStart, endTime(item, newStart));
        order.setServiceStartAt(newStart);
        order.setServiceEndAt(endTime(item, newStart));
        ServiceOrder saved = saveGuardingSlot(order);
        writeRescheduleLog(saved, oldStart, newStart, operator.id());
        notificationService.send(saved.getUserId(), "改约提醒",
                "订单 " + saved.getOrderNo() + " 的上门时间已调整。", NotificationType.RESCHEDULE);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    /** 改派：待确认或已拒绝订单可重新指派人员并回到待确认。 */
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse reassign(AuthUser operator, Long id, Long staffId) {
        ServiceOrder order = findOrderForUpdate(id);
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM && order.getStatus() != OrderStatus.REJECTED) {
            throw statusError();
        }
        Staff newStaff = requireBookableStaff(staffId);
        OrderStatus from = order.getStatus();
        Long oldStaffId = order.getStaffId();
        order.setStatus(orderStatusMachine.transit(from, Action.REASSIGN));
        order.setStaffId(newStaff.getId());
        order.setCancelledAt(null);
        order.setCancelledBy(null);
        order.setCancelReason(null);
        order.setAcceptedAt(null);
        ServiceOrder saved = saveGuardingSlot(order);
        writeReassignLog(saved, from, oldStaffId, newStaff.getId(), operator.id(), "改派给 " + newStaff.getName());
        return OrderResponse.from(saved, newStaff.getName());
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAdmin(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        if (paymentRepository.existsByOrderId(id) || refundRepository.existsByOrderId(id)) {
            throw new BizException(80006, "订单存在支付或退款记录，不可删除", HttpStatus.CONFLICT);
        }
        // 审计日志不随订单删除，保留删除动作与订单号快照。
        auditLogService.record(operator, "ORDER", "UPDATE", "SERVICE_ORDER", id,
                "删除订单：" + order.getOrderNo());
        operationLogRepository.deleteByOrderId(id);
        orderRepository.delete(order);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private ServiceOrder findOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
    }

    private ServiceOrder findOrderForUpdate(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
    }

    private Staff requireStaff(Long staffId) {
        return staffRepository.findById(staffId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    /** 下单/改派可选人员：未公开、已驳回、被拉黑的人员不可被指派。 */
    private Staff requireBookableStaff(Long staffId) {
        Staff staff = requireStaff(staffId);
        if (Boolean.TRUE.equals(staff.getBlockedFlag())
                || staff.getStatus() == StaffStatus.PENDING_REVIEW
                || staff.getStatus() == StaffStatus.REJECTED) {
            throw new BizException(70001, "服务人员不可接单", HttpStatus.NOT_FOUND);
        }
        return staff;
    }

    /**
     * 接单时占用服务人员：同一人员可同时存在多笔已确认订单，
     * 因此已是 BOOKED 时保持不变，只有 IDLE / SERVED 才流转到 BOOKED。
     */
    private Staff occupyStaff(Long staffId) {
        if (staffId == null) {
            return null;
        }
        Staff staff = requireStaff(staffId);
        if (Boolean.TRUE.equals(staff.getBlockedFlag())) {
            throw new BizException(2001, "服务人员已被拉黑，不可接单", HttpStatus.CONFLICT);
        }
        StaffStatus status = staff.getStatus();
        if (status == StaffStatus.IDLE) {
            staff.setStatus(statusMachine.link(status, StaffAction.RESERVE));
        } else if (status == StaffStatus.SERVED) {
            // 已成交等待结算回流的人员重新接单：先回流空闲再占用
            staff.setStatus(statusMachine.link(statusMachine.link(status, StaffAction.RECYCLE),
                    StaffAction.RESERVE));
        } else if (status != StaffStatus.BOOKED) {
            throw new BizException(2001, "服务人员当前状态不可接单：" + status, HttpStatus.CONFLICT);
        }
        return staffRepository.save(staff);
    }

    private void releaseStaff(Long orderId, Long staffId) {
        if (staffId == null) {
            return;
        }
        boolean hasOtherConfirmed = orderRepository.existsByStaffIdAndStatusAndIdNot(
                staffId, OrderStatus.CONFIRMED, orderId);
        if (hasOtherConfirmed) {
            return;
        }
        staffRepository.findById(staffId).ifPresent(staff -> {
            if (staff.getStatus() == StaffStatus.BOOKED) {
                staff.setStatus(statusMachine.link(staff.getStatus(), StaffAction.RELEASE));
                staffRepository.save(staff);
            }
        });
    }

    /**
     * 接单成功后，自动取消同一项目同一时间片、或同一服务人员同一时间片的其他待确认订单。
     * 对应 EX-02 与 docs/03 第七节。
     */
    private void cancelCompetingPendingOrders(ServiceOrder confirmed) {
        LocalDateTime slotStart = slotStart(confirmed.getServiceStartAt());
        LocalDateTime slotEnd = slotStart.plusMinutes(30);
        List<ServiceOrder> competitors = orderRepository.findCompetingByItem(
                confirmed.getItemId(), OrderStatus.PENDING_CONFIRM, slotStart, slotEnd);
        if (confirmed.getStaffId() != null) {
            competitors = new java.util.ArrayList<>(competitors);
            competitors.addAll(orderRepository.findCompetingByStaff(
                    confirmed.getStaffId(), OrderStatus.PENDING_CONFIRM, slotStart, slotEnd));
        }

        Set<Long> handled = new HashSet<>();
        for (ServiceOrder other : competitors) {
            if (other.getId().equals(confirmed.getId()) || !handled.add(other.getId())) {
                continue;
            }
            OrderStatus from = other.getStatus();
            other.setStatus(orderStatusMachine.transit(from, Action.CANCEL));
            other.setCancelledAt(LocalDateTime.now());
            other.setCancelledBy(OperatorType.SYSTEM);
            other.setCancelReason("同一服务项目或服务人员该时段已确认其他订单，系统自动取消");
            orderRepository.save(other);
            writeLog(other, OrderAction.CANCEL, from, OrderStatus.CANCELLED, OperatorType.SYSTEM, null,
                    other.getCancelReason());
            notificationService.send(other.getUserId(), "订单已自动取消",
                    "订单 " + other.getOrderNo() + " 因该时段已被其他订单占用，已自动取消。",
                    NotificationType.ORDER);
        }
    }

    /** 30 分钟时间片起点，与数据库生成列口径一致。 */
    private LocalDateTime slotStart(LocalDateTime start) {
        int minute = start.getMinute() < 30 ? 0 : 30;
        return start.withMinute(minute).withSecond(0).withNano(0);
    }

    /** 在事务内立即 flush，把唯一索引冲突翻译为 80003，而不是泄漏为数据库错误。 */
    private void flushGuardingSlot(ServiceOrder order) {
        try {
            orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(80003, "该服务时段已被占用", HttpStatus.CONFLICT);
        }
    }

    private ServiceOrder saveGuardingSlot(ServiceOrder order) {
        try {
            return orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(80003, "该服务时段已被占用", HttpStatus.CONFLICT);
        }
    }

    private CancelQuoteResponse quote(ServiceOrder order) {
        long total = order.getTotalAmountFen() == null ? 0 : order.getTotalAmountFen();
        long refunded = order.getRefundedFen() == null ? 0 : order.getRefundedFen();
        if (order.getStatus() == OrderStatus.COMPLETED
                || order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.REJECTED) {
            return new CancelQuoteResponse(false, 0, 0, "当前订单状态不可取消");
        }
        if (order.getStatus() == OrderStatus.CONFIRMED
                && !order.getServiceStartAt().isAfter(LocalDateTime.now())) {
            return new CancelQuoteResponse(false, 0, 0, "服务已开始，不可取消");
        }
        long refundable = Math.max(0, total - refunded - CANCEL_FEE_FEN);
        return new CancelQuoteResponse(true, CANCEL_FEE_FEN, refundable, CANCEL_RULE);
    }

    private void assertNoTimeConflict(List<ServiceOrder> activeOrders, LocalDateTime start, LocalDateTime end) {
        LocalDateTime newEnd = end == null ? start.plusMinutes(30) : end;
        for (ServiceOrder other : activeOrders) {
            LocalDateTime otherStart = other.getServiceStartAt();
            LocalDateTime otherEnd = other.getServiceEndAt() == null
                    ? otherStart.plusMinutes(30) : other.getServiceEndAt();
            if (start.isBefore(otherEnd) && otherStart.isBefore(newEnd)) {
                throw new BizException(80002, "该时段已有进行中的订单，请选择其他时间", HttpStatus.CONFLICT);
            }
        }
    }

    /**
     * 数据权限：订单归属校验以数据库字段为准，不信任前端传入的 ID。
     */
    private void requireOwner(ServiceOrder order, Long currentUserId) {
        if (!order.getUserId().equals(currentUserId)) {
            throw new BizException(1003, "无权限操作该订单", HttpStatus.FORBIDDEN);
        }
    }

    private void requireAccess(AuthUser operator, ServiceOrder order) {
        if (isAdmin(operator) || order.getUserId().equals(operator.id())) {
            return;
        }
        if (operator.role() == UserRole.STAFF) {
            Staff staff = staffRepository.findByUserId(operator.id()).orElse(null);
            if (staff != null && staff.getId().equals(order.getStaffId())) {
                return;
            }
        }
        throw new BizException(1003, "无权限操作该订单", HttpStatus.FORBIDDEN);
    }

    /** 接单/拒单：仅被指派服务人员或管理员。 */
    private void requireStaffOrAdmin(AuthUser operator, ServiceOrder order) {
        if (isAdmin(operator)) {
            return;
        }
        if (operator.role() == UserRole.STAFF) {
            Staff staff = staffRepository.findByUserId(operator.id()).orElse(null);
            if (staff != null && staff.getId().equals(order.getStaffId())) {
                return;
            }
        }
        throw new BizException(1003, "无权限操作该订单", HttpStatus.FORBIDDEN);
    }

    /** 取消：客户本人或管理员。 */
    private void requireCustomerOrAdmin(AuthUser operator, ServiceOrder order) {
        if (isAdmin(operator) || order.getUserId().equals(operator.id())) {
            return;
        }
        throw new BizException(1003, "无权限操作该订单", HttpStatus.FORBIDDEN);
    }

    /** 订单详情：客户本人、被指派服务人员、管理员，其他返回 80005。 */
    private void requireDetailAccess(AuthUser operator, ServiceOrder order) {
        if (isAdmin(operator) || order.getUserId().equals(operator.id())) {
            return;
        }
        if (operator.role() == UserRole.STAFF) {
            Staff staff = staffRepository.findByUserId(operator.id()).orElse(null);
            if (staff != null && staff.getId().equals(order.getStaffId())) {
                return;
            }
        }
        throw new BizException(80005, "无权访问该订单", HttpStatus.FORBIDDEN);
    }

    private Staff requireOwnStaff(AuthUser operator) {
        if (operator.role() != UserRole.STAFF) {
            throw new BizException(1003, "仅服务人员可按服务人员视角查看订单", HttpStatus.FORBIDDEN);
        }
        return staffRepository.findByUserId(operator.id())
                .orElseThrow(() -> new BizException(1003, "服务人员档案不存在", HttpStatus.FORBIDDEN));
    }

    private boolean isAdmin(AuthUser operator) {
        return operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN;
    }

    private OperatorType operatorType(AuthUser operator) {
        if (isAdmin(operator)) {
            return OperatorType.ADMIN;
        }
        return operator.role() == UserRole.STAFF ? OperatorType.STAFF : OperatorType.USER;
    }

    private BizException statusError() {
        return new BizException(80002, "当前订单状态不允许该操作", HttpStatus.CONFLICT);
    }

    private Long savedId(ServiceOrder order) {
        return order.getId();
    }

    private LocalDateTime endTime(ServiceItem item, LocalDateTime start) {
        if (item == null || item.getDurationMinutes() == null || item.getDurationMinutes() <= 0) {
            return null;
        }
        return start.plusMinutes(item.getDurationMinutes());
    }

    private String generateOrderNo() {
        String base = "HS" + LocalDateTime.now().format(ORDER_NO_FORMATTER);
        for (int i = 0; i < 5; i++) {
            String candidate = base + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
            if (!orderRepository.existsByOrderNo(candidate)) {
                return candidate;
            }
        }
        throw new BizException(50001, "订单号生成失败，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private PageResult<OrderResponse> toPageResult(Page<ServiceOrder> page) {
        Set<Long> staffIds = page.getContent().stream()
                .map(ServiceOrder::getStaffId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = staffIds.isEmpty()
                ? Map.of()
                : staffRepository.findAllById(staffIds).stream()
                        .collect(Collectors.toMap(Staff::getId, Staff::getName, (left, right) -> left));
        return PageResult.from(page, order -> OrderResponse.from(order,
                order.getStaffId() == null ? null : names.get(order.getStaffId())));
    }

    private String staffName(Long staffId) {
        return staffId == null ? null : staffRepository.findById(staffId).map(Staff::getName).orElse(null);
    }

    private void writeLog(ServiceOrder order, OrderAction action, OrderStatus from, OrderStatus to,
                          OperatorType operatorType, Long operatorId, String reason) {
        OrderOperationLog log = new OrderOperationLog();
        log.setOrderId(order.getId());
        log.setAction(action);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId);
        log.setReason(reason);
        operationLogRepository.save(log);
    }

    private void writeRescheduleLog(ServiceOrder order, LocalDateTime oldStart, LocalDateTime newStart,
                                    Long operatorId) {
        OrderOperationLog log = new OrderOperationLog();
        log.setOrderId(order.getId());
        log.setAction(OrderAction.RESCHEDULE);
        log.setFromStatus(order.getStatus());
        log.setToStatus(order.getStatus());
        log.setOperatorType(OperatorType.USER);
        log.setOperatorId(operatorId);
        log.setOldServiceStartAt(oldStart);
        log.setNewServiceStartAt(newStart);
        operationLogRepository.save(log);
    }

    private void writeReassignLog(ServiceOrder order, OrderStatus from, Long oldStaffId, Long newStaffId,
                                  Long operatorId, String reason) {
        OrderOperationLog log = new OrderOperationLog();
        log.setOrderId(order.getId());
        log.setAction(OrderAction.REASSIGN);
        log.setFromStatus(from);
        log.setToStatus(OrderStatus.PENDING_CONFIRM);
        log.setOperatorType(OperatorType.ADMIN);
        log.setOperatorId(operatorId);
        log.setOldStaffId(oldStaffId);
        log.setNewStaffId(newStaffId);
        log.setReason(reason);
        operationLogRepository.save(log);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
