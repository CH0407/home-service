package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.AppointmentConvertRequest;
import com.homeservice.dto.request.AppointmentRequest;
import com.homeservice.dto.request.OrderCreateRequest;
import com.homeservice.dto.response.AppointmentConvertResponse;
import com.homeservice.dto.response.AppointmentResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.entity.Appointment;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.AppointmentStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * 预约单：按当前用户归属做 CRUD，并支持把预约转为正式订单。
 *
 * <p>转订单复用 {@link ServiceOrderService#create} 的全部下单校验（预约时限、
 * 重复在途单、时段冲突、人员排班与归属校验），保证两条入口口径一致。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderService orderService;
    private final PlatformConfigService configService;

    public PageResult<AppointmentResponse> listMine(Long userId, AppointmentStatus status, LocalDate serviceDate,
                                                    String keyword, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        return PageResult.from(
                appointmentRepository.searchByUser(userId, status, serviceDate, blankToNull(keyword), pageable),
                AppointmentResponse::from);
    }

    public AppointmentResponse getMine(Long userId, Long id) {
        return AppointmentResponse.from(findOwned(userId, id));
    }

    @Transactional
    public AppointmentResponse create(Long userId, AppointmentRequest request) {
        ServiceItem item = requireOnSaleItem(request.itemId());
        Appointment appointment = new Appointment();
        appointment.setUserId(userId);
        // 状态由服务端控制：新建预约固定为待确认，避免客户端直接写入已确认/已完成
        appointment.setStatus(AppointmentStatus.PENDING_CONFIRM);
        apply(appointment, request, item);
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponse update(Long userId, Long id, AppointmentRequest request) {
        Appointment appointment = findOwned(userId, id);
        assertNotConverted(appointment);
        ServiceItem item = requireOnSaleItem(request.itemId());
        apply(appointment, request, item);
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Appointment appointment = findOwned(userId, id);
        assertNotConverted(appointment);
        appointmentRepository.delete(appointment);
    }

    /**
     * 预约转订单：可补选项目、可选指派人员，按正常下单规则校验上门时间。
     * 成功后预约状态置为 CONVERTED 并回写 order_id。
     */
    @Transactional(rollbackFor = Exception.class)
    public AppointmentConvertResponse convert(AuthUser operator, Long id, AppointmentConvertRequest request) {
        Appointment appointment = findOwned(operator.id(), id);
        if (appointment.getStatus() == AppointmentStatus.CONVERTED || appointment.getOrderId() != null) {
            throw new BizException(130002, "该预约已转为订单，不可重复转换", HttpStatus.CONFLICT);
        }
        if (appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BizException(130002, "当前预约状态不允许转为订单", HttpStatus.CONFLICT);
        }
        Long itemId = request.itemId() == null ? appointment.getItemId() : request.itemId();
        OrderCreateRequest orderRequest = new OrderCreateRequest(
                itemId,
                1,
                request.staffId(),
                null,
                appointment.getCustomerName(),
                appointment.getCustomerPhone(),
                appointment.getAddress(),
                request.serviceStartAt(),
                appointment.getNote());
        OrderResponse order = orderService.create(operator, orderRequest);
        // 转单上门日期必须与预约日期一致，避免绕开预约单上的日期快照（校验在下单规则之后，保持错误码与普通下单一致）
        if (!order.serviceStartAt().toLocalDate().equals(appointment.getServiceDate())) {
            throw new BizException(130003, "转单的上门时间日期必须与预约日期一致", HttpStatus.CONFLICT);
        }

        appointment.setOrderId(order.id());
        appointment.setStatus(AppointmentStatus.CONVERTED);
        // 转换时补选了项目则同步回写预约快照，保持预约与订单一致
        appointment.setItemId(order.itemId());
        appointment.setItemNameSnapshot(order.itemNameSnapshot());
        appointmentRepository.save(appointment);
        return new AppointmentConvertResponse(appointment.getId(), appointment.getStatus(),
                order.id(), order.orderNo());
    }

    private void apply(Appointment appointment, AppointmentRequest request, ServiceItem item) {
        validateServiceDate(request.serviceDate());
        appointment.setItemId(item.getId());
        appointment.setItemNameSnapshot(item.getName());
        appointment.setServiceDate(request.serviceDate());
        appointment.setTimeSlot(request.timeSlot().trim());
        appointment.setCustomerName(request.customerName().trim());
        appointment.setCustomerPhone(request.customerPhone().trim());
        appointment.setAddress(request.address().trim());
        appointment.setNote(request.note());
    }

    private void validateServiceDate(LocalDate serviceDate) {
        LocalDate today = LocalDate.now();
        if (serviceDate.isBefore(today)) {
            throw new BizException(10001, "预约日期不能早于今天");
        }
        int advanceDays = configService.advanceDays();
        if (serviceDate.isAfter(today.plusDays(advanceDays))) {
            throw new BizException(10001, "最多可预约未来 " + advanceDays + " 天内的服务");
        }
    }

    private void assertNotConverted(Appointment appointment) {
        if (appointment.getStatus() == AppointmentStatus.CONVERTED || appointment.getOrderId() != null) {
            throw new BizException(130002, "已转为订单的预约不可修改或删除", HttpStatus.CONFLICT);
        }
    }

    private Appointment findOwned(Long userId, Long id) {
        return appointmentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(130001, "预约不存在", HttpStatus.NOT_FOUND));
    }

    private ServiceItem requireOnSaleItem(Long itemId) {
        ServiceItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(80004, "服务项目已下架", HttpStatus.CONFLICT);
        }
        return item;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
