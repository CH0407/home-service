package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.OrderCreateRequest;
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
import com.homeservice.repository.UserAddressRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
public class OrderService {

    private static final DateTimeFormatter ORDER_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ServiceOrderRepository orderRepository;
    private final ServiceItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final UserAddressRepository addressRepository;
    private final OrderOperationLogRepository operationLogRepository;
    private final OrderPaymentRepository paymentRepository;
    private final OrderRefundRepository refundRepository;
    private final NotificationService notificationService;

    @Transactional
    public OrderResponse create(AuthUser operator, OrderCreateRequest request) {
        if (isAdmin(operator)) {
            throw new BizException(1003, "管理员与超级管理员不参与交易", HttpStatus.FORBIDDEN);
        }
        Long userId = operator.id();
        ServiceItem item = itemRepository.findById(request.itemId())
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(80004, "服务项目已下架", HttpStatus.CONFLICT);
        }
        Staff staff = request.staffId() == null ? null : requireStaff(request.staffId());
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
        order.setRefundedFen(0);
        order.setRemark(request.remark());

        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CREATE, null, OrderStatus.PENDING_CONFIRM,
                OperatorType.USER, userId, null);
        return OrderResponse.from(saved, staff == null ? null : staff.getName());
    }

    public PageResult<OrderResponse> listMine(Long userId, OrderStatus status, String keyword,
                                              Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        return toPageResult(orderRepository.searchByUser(userId, status, blankToNull(keyword), pageable));
    }

    public PageResult<OrderResponse> listAll(OrderStatus status, String keyword, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        return toPageResult(orderRepository.searchAll(status, blankToNull(keyword), pageable));
    }

    public OrderResponse getMine(Long userId, Long id) {
        ServiceOrder order = findOrder(id);
        requireOwner(order, userId);
        return OrderResponse.from(order, staffName(order.getStaffId()));
    }

    public OrderResponse getAdmin(Long id) {
        ServiceOrder order = findOrder(id);
        return OrderResponse.from(order, staffName(order.getStaffId()));
    }

    @Transactional
    public OrderResponse confirm(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        requireAccess(operator, order);
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM) {
            throw statusError();
        }
        order.setStatus(OrderStatus.CONFIRMED);
        order.setAcceptedAt(LocalDateTime.now());
        Staff staff = occupyStaff(order.getStaffId());
        ServiceOrder saved = saveGuardingSlot(order);
        writeLog(saved, OrderAction.CONFIRM, OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED,
                operatorType(operator), operator.id(), null);
        notificationService.send(saved.getUserId(), "订单已确认",
                "订单 " + saved.getOrderNo() + " 已确认，请按时在家等候。", NotificationType.ORDER);
        return OrderResponse.from(saved, staff == null ? null : staff.getName());
    }

    @Transactional
    public OrderResponse reject(AuthUser operator, Long id, String reason) {
        ServiceOrder order = findOrder(id);
        requireAccess(operator, order);
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM) {
            throw statusError();
        }
        String trimmed = reason == null ? null : reason.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            throw new BizException(10001, "拒绝理由不能为空");
        }
        order.setStatus(OrderStatus.REJECTED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledBy(operatorType(operator));
        order.setCancelReason(trimmed);
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.REJECT, OrderStatus.PENDING_CONFIRM, OrderStatus.REJECTED,
                operatorType(operator), operator.id(), trimmed);
        notificationService.send(saved.getUserId(), "订单已拒绝",
                "订单 " + saved.getOrderNo() + " 已被拒绝：" + trimmed, NotificationType.ORDER);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional
    public OrderResponse cancel(AuthUser operator, Long id, String reason) {
        ServiceOrder order = findOrder(id);
        requireAccess(operator, order);
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM && order.getStatus() != OrderStatus.CONFIRMED) {
            throw statusError();
        }
        OrderStatus from = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledBy(operatorType(operator));
        order.setCancelReason(reason == null ? null : reason.trim());
        order.setCancelFeeFen(0);
        releaseStaff(order.getStaffId());
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CANCEL, from, OrderStatus.CANCELLED,
                operatorType(operator), operator.id(), saved.getCancelReason());
        notificationService.send(saved.getUserId(), "订单已取消",
                "订单 " + saved.getOrderNo() + " 已取消。", NotificationType.ORDER);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional
    public OrderResponse complete(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        requireAccess(operator, order);
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw statusError();
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        if (order.getStaffId() != null) {
            staffRepository.findById(order.getStaffId()).ifPresent(staff -> {
                if (staff.getStatus() == StaffStatus.BOOKED) {
                    staff.setStatus(StaffStatus.SERVED);
                }
                staff.setServedCount(staff.getServedCount() + 1);
                staffRepository.save(staff);
            });
        }
        itemRepository.findById(order.getItemId()).ifPresent(item -> {
            item.setSalesCount(item.getSalesCount() + 1);
            itemRepository.save(item);
        });
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.COMPLETE, OrderStatus.CONFIRMED, OrderStatus.COMPLETED,
                operatorType(operator), operator.id(), null);
        notificationService.send(saved.getUserId(), "订单已完成",
                "订单 " + saved.getOrderNo() + " 已完成，感谢使用。", NotificationType.ORDER);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional
    public OrderResponse reschedule(AuthUser operator, Long id, LocalDateTime newStart) {
        ServiceOrder order = findOrder(id);
        requireOwner(order, operator.id());
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM && order.getStatus() != OrderStatus.CONFIRMED) {
            throw statusError();
        }
        LocalDateTime oldStart = order.getServiceStartAt();
        ServiceItem item = itemRepository.findById(order.getItemId()).orElse(null);
        order.setServiceStartAt(newStart);
        order.setServiceEndAt(endTime(item, newStart));
        ServiceOrder saved = saveGuardingSlot(order);
        writeRescheduleLog(saved, oldStart, newStart, operator.id());
        notificationService.send(saved.getUserId(), "改约提醒",
                "订单 " + saved.getOrderNo() + " 的上门时间已调整。", NotificationType.RESCHEDULE);
        return OrderResponse.from(saved, staffName(saved.getStaffId()));
    }

    @Transactional
    public OrderResponse reassign(AuthUser operator, Long id, Long staffId) {
        ServiceOrder order = findOrder(id);
        if (order.getStatus() != OrderStatus.REJECTED && order.getStatus() != OrderStatus.PENDING_CONFIRM) {
            throw statusError();
        }
        Staff newStaff = requireStaff(staffId);
        if (Boolean.TRUE.equals(newStaff.getBlockedFlag())) {
            throw new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND);
        }
        OrderStatus from = order.getStatus();
        Long oldStaffId = order.getStaffId();
        if (oldStaffId != null && !oldStaffId.equals(newStaff.getId())) {
            releaseStaff(oldStaffId);
        }
        order.setStaffId(newStaff.getId());
        order.setStatus(OrderStatus.PENDING_CONFIRM);
        order.setCancelledAt(null);
        order.setCancelledBy(null);
        order.setCancelReason(null);
        order.setAcceptedAt(null);
        if (newStaff.getStatus() == StaffStatus.IDLE) {
            newStaff.setStatus(StaffStatus.BOOKED);
            staffRepository.save(newStaff);
        }
        ServiceOrder saved = saveGuardingSlot(order);
        writeReassignLog(saved, from, oldStaffId, newStaff.getId(), operator.id(), "改派给 " + newStaff.getName());
        return OrderResponse.from(saved, newStaff.getName());
    }

    @Transactional
    public void deleteAdmin(Long id) {
        ServiceOrder order = findOrder(id);
        if (paymentRepository.existsByOrderId(id) || refundRepository.existsByOrderId(id)) {
            throw new BizException(80006, "订单存在支付或退款记录，不可删除", HttpStatus.CONFLICT);
        }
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

    private Staff requireStaff(Long staffId) {
        return staffRepository.findById(staffId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    private Staff occupyStaff(Long staffId) {
        if (staffId == null) {
            return null;
        }
        Staff staff = requireStaff(staffId);
        if (staff.getStatus() == StaffStatus.IDLE) {
            staff.setStatus(StaffStatus.BOOKED);
            staffRepository.save(staff);
        }
        return staff;
    }

    private void releaseStaff(Long staffId) {
        if (staffId == null) {
            return;
        }
        staffRepository.findById(staffId).ifPresent(staff -> {
            if (staff.getStatus() == StaffStatus.BOOKED) {
                staff.setStatus(StaffStatus.IDLE);
                staffRepository.save(staff);
            }
        });
    }

    private ServiceOrder saveGuardingSlot(ServiceOrder order) {
        try {
            return orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(80003, "该服务时段已被占用", HttpStatus.CONFLICT);
        }
    }

    /**
     * 数据权限：订单归属校验以数据库字段为准，不信任前端传入的 ID。
     * 修改订单前必须确认订单属于当前用户（对应 item.getSellerId() 的归属判断）。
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
