package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.OrderCreateRequest;
import com.homeservice.dto.response.CancelQuoteResponse;
import com.homeservice.dto.response.OrderResponse;
import com.homeservice.entity.OrderOperationLog;
import com.homeservice.entity.OrderPayment;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.OperatorType;
import com.homeservice.entity.enums.OrderAction;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.PaymentChannel;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.OrderOperationLogRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.OrderRefundRepository;
import com.homeservice.repository.ComplaintRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
            Set.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED, OrderStatus.IN_SERVICE);
    /** 已占用服务人员完整时段的订单状态。 */
    private static final Set<OrderStatus> OCCUPIED_STATUSES =
            Set.of(OrderStatus.CONFIRMED, OrderStatus.IN_SERVICE, OrderStatus.COMPLETION_PENDING);
    /** EX-09 在途订单上限、超时取消、取消费均由平台参数中心配置（V14 / V17 platform_configs）。 */
    private static final String CANCEL_FEE_REASON = "订单取消自动退款";
    private static final int TIMEOUT_BATCH_SIZE = 200;
    /** 开始服务现场照片：1-3 张，且必须是平台上传接口返回的地址。 */
    private static final int MAX_SERVICE_PHOTOS = 3;
    private static final String UPLOAD_PREFIX = "/uploads/";

    private final ServiceOrderRepository orderRepository;
    private final ServiceItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final SysUserRepository userRepository;
    private final UserAddressRepository addressRepository;
    private final OrderOperationLogRepository operationLogRepository;
    private final OrderPaymentRepository paymentRepository;
    private final OrderRefundRepository refundRepository;
    private final ComplaintRepository complaintRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final StaffScoreService staffScoreService;
    private final ItemStatusMachine statusMachine;
    private final ServiceOrderStatusMachine orderStatusMachine;
    private final PlatformConfigService configService;
    private final StaffScheduleService scheduleService;
    private final ServicePricingService pricingService;
    private final StaffQualificationService qualificationService;
    private final RefundService refundService;
    private final JsonMapper jsonMapper;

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
        ServicePricingService.PricingResult pricing = pricingService.calculate(item, request.quantity());
        // 预约时限：最晚提前量 + 可提前预约天数，与可约时段列表口径保持一致
        assertWithinBookingWindow(request.serviceStartAt());
        Staff staff = request.staffId() == null ? null
                : requireBookableStaff(request.staffId(), item.getCategoryId());
        if (staff != null && staff.getUserId().equals(userId)) {
            throw new BizException(1003, "不能同时作为订单客户与服务人员", HttpStatus.FORBIDDEN);
        }
        assertSlotAligned(request.serviceStartAt());
        // 按时段选人：所选人员的已排班窗口与已有订单时段均需可用
        if (staff != null) {
            scheduleService.validateBooking(staff.getId(), request.serviceStartAt(),
                    endTime(item, request.quantity(), request.serviceStartAt()));
        }
        if (orderRepository.existsByUserIdAndItemIdAndStatusIn(userId, item.getId(), ACTIVE_STATUSES)) {
            throw new BizException(80002, "该服务项目已有进行中的订单，请勿重复下单", HttpStatus.CONFLICT);
        }
        List<ServiceOrder> activeOrders = orderRepository.findByUserIdAndStatusIn(userId, ACTIVE_STATUSES);
        if (activeOrders.size() >= configService.maxActiveOrdersPerUser()) {
            throw new BizException(80002, "在途订单数量已达上限，请先完成或取消已有订单", HttpStatus.CONFLICT);
        }
        assertNoTimeConflict(activeOrders, request.serviceStartAt(),
                endTime(item, request.quantity(), request.serviceStartAt()));
        if (request.addressId() != null) {
            addressRepository.findByIdAndUserId(request.addressId(), userId)
                    .orElseThrow(() -> new BizException(40400, "地址不存在", HttpStatus.NOT_FOUND));
        }

        ServiceOrder order = new ServiceOrder();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setItemId(item.getId());
        order.setStaffId(staff == null ? null : staff.getId());
        order.setOfferExpiresAt(staff == null ? null
                : LocalDateTime.now().plusMinutes(configService.workerOfferTimeoutMinutes()));
        order.setAddressId(request.addressId());
        order.setContactName(request.contactName().trim());
        order.setContactPhone(request.contactPhone().trim());
        order.setAddressText(request.addressText().trim());
        order.setItemNameSnapshot(item.getName());
        order.setUnitPriceFen(item.getPriceFen());
        order.setQuantity(request.quantity());
        order.setTotalAmountFen((long) pricing.totalAmountFen());
        order.setStatus(OrderStatus.PENDING_CONFIRM);
        order.setServiceStartAt(request.serviceStartAt());
        order.setServiceEndAt(endTime(item, request.quantity(), request.serviceStartAt()));
        order.setCancelFeeFen(0);
        order.setRefundedFen(0L);
        order.setRemark(request.remark());

        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.CREATE, null, OrderStatus.PENDING_CONFIRM,
                OperatorType.USER, userId, null);
        if (staff != null) {
            // 订单已指派服务人员：通知该人员账号及时确认接单；通知异常不影响订单创建事务
            try {
                notificationService.send(staff.getUserId(), "您有新的待确认订单",
                        "订单 " + saved.getOrderNo() + " 已指派给您，请尽快确认接单",
                        NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
            } catch (Exception ex) {
                log.warn("订单 {} 指派通知发送失败：{}", saved.getOrderNo(), ex.getMessage());
            }
        }
        return toResponse(saved, operator);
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
                    blankToNull(keyword), pageable), operator);
        }
        if (!"customer".equals(normalized)) {
            throw new BizException(10001, "订单视角仅支持 customer 或 staff");
        }
        return toPageResult(orderRepository.searchByUser(operator.id(), status,
                blankToNull(keyword), pageable), operator);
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
        return toResponse(order, operator);
    }

    public OrderResponse getAdmin(Long id) {
        ServiceOrder order = findOrder(id);
        return toResponse(order);
    }

    /** 取消试算：返回是否可取消、取消费、预计退款与规则说明。 */
    public CancelQuoteResponse quoteCancel(AuthUser operator, Long id) {
        ServiceOrder order = findOrder(id);
        requireCustomerOrAdmin(operator, order);
        return quote(order);
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse confirm(AuthUser operator, Long id) {
        // 先锁订单行，再锁服务人员行：同一订单重复确认、同一人员的并发接单串行化。
        ServiceOrder order = findOrderForUpdate(id);
        requireStaffOrAdmin(operator, order);
        if (order.getStaffId() == null) {
            throw new BizException(80002, "订单未指派服务人员，无法确认接单", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now();
        if (order.getOfferExpiresAt() != null && !order.getOfferExpiresAt().isAfter(now)) {
            throw new BizException(80002, "接单邀请已失效，请等待平台重新派单", HttpStatus.CONFLICT);
        }
        // 锁定服务人员行，按完整服务时段校验是否与该人员其他已占用订单重叠。
        staffRepository.findByIdForUpdate(order.getStaffId())
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        validateStaffIntervalAvailable(order.getStaffId(), order.getServiceStartAt(), order.getServiceEndAt(),
                order.getId());

        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.CONFIRM));
        order.setAcceptedAt(now);
        order.setOfferExpiresAt(null);
        Staff staff = occupyStaff(order.getStaffId());
        cancelCompetingPendingOrders(order);
        ServiceOrder saved = orderRepository.saveAndFlush(order);
        writeLog(saved, OrderAction.CONFIRM, from, OrderStatus.CONFIRMED,
                operatorType(operator), operator.id(), null);
        log.info("order confirmed: orderId={}, orderNo={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), operator.id());
        notificationService.send(saved.getUserId(), "订单已确认",
                "订单 " + saved.getOrderNo() + " 已确认，请按时在家等候。", NotificationType.ORDER,
                NotificationRelatedType.ORDER, saved.getId());
        return toResponse(saved, operator);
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
        long refunded = refundUnrefunded(saved, "订单被拒绝自动退款", operator.id());
        log.info("order rejected: orderId={}, orderNo={}, operatorId={}, refundFen={}",
                saved.getId(), saved.getOrderNo(), operator.id(), refunded);
        String message = "订单 " + saved.getOrderNo() + " 已被拒绝：" + trimmed
                + (refunded > 0 ? "，已发起退款 " + fenToYuan(refunded) + " 元。" : "");
        notificationService.send(saved.getUserId(), "订单已拒绝", message, NotificationType.ORDER,
                NotificationRelatedType.ORDER, saved.getId());
        return toResponse(saved, operator);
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
        // 已关闭订单仅补退剩余款项，不再重复流转状态。
        boolean terminalRefundOnly = from == OrderStatus.CANCELLED || from == OrderStatus.REJECTED;
        if (!terminalRefundOnly) {
            order.setStatus(orderStatusMachine.transit(from, Action.CANCEL));
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelledBy(operatorType(operator));
            order.setCancelReason(reason == null ? null : reason.trim());
            order.setCancelFeeFen(quote.cancelFeeFen());
            // 只有已确认订单才占用了服务人员；取消后若该人员没有其他占用订单则释放。
            if (from == OrderStatus.CONFIRMED) {
                releaseStaff(order.getId(), order.getStaffId());
            }
        }
        ServiceOrder saved = orderRepository.save(order);
        // 已支付订单取消：同事务内按试算金额生成退款单并回写已退金额
        long refunded = quote.refundableFen() > 0
                ? applyCancellationRefund(saved, quote, operator.id())
                : 0L;
        writeLog(saved, OrderAction.CANCEL, from, saved.getStatus(),
                operatorType(operator), operator.id(),
                terminalRefundOnly ? "退还剩余已付金额" : saved.getCancelReason());
        log.info("order cancelled: orderId={}, orderNo={}, from={}, cancelFeeFen={}, refundFen={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), from, quote.cancelFeeFen(), refunded, operator.id());
        PaymentChannel paidChannel = latestSuccessChannel(saved.getId());
        String message = refunded > 0
                ? (paidChannel == PaymentChannel.MOCK
                ? "订单 " + saved.getOrderNo() + " 已取消，测试退款 " + fenToYuan(refunded) + " 元已记录。"
                : "订单 " + saved.getOrderNo() + " 已取消，退款已登记等待渠道处理。")
                : "订单 " + saved.getOrderNo() + " 已取消。";
        notificationService.send(saved.getUserId(), "订单已取消", message, NotificationType.ORDER,
                NotificationRelatedType.ORDER, saved.getId());
        return toResponse(saved, operator);
    }

    /**
     * 开始服务：仅被指派服务人员或管理员可操作，必须上传 1-3 张现场照片。
     * 状态流转「已确认 → 服务中」，之后才允许确认完成。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse start(AuthUser operator, Long id, List<String> photos) {
        ServiceOrder order = findOrderForUpdate(id);
        requireStaffOrAdmin(operator, order);
        requirePaidBeforeService(order);
        List<String> normalized = normalizePhotos(photos);
        OrderStatus from = order.getStatus();
        order.setStatus(orderStatusMachine.transit(from, Action.START));
        order.setStartedAt(LocalDateTime.now());
        order.setServicePhotos(jsonMapper.writeValueAsString(normalized));
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.START, from, OrderStatus.IN_SERVICE,
                operatorType(operator), operator.id(), "现场照片 " + normalized.size() + " 张");
        log.info("order started: orderId={}, orderNo={}, photos={}, operatorId={}",
                saved.getId(), saved.getOrderNo(), normalized.size(), operator.id());
        notificationService.send(saved.getUserId(), "服务已开始",
                "订单 " + saved.getOrderNo() + " 的服务人员已到达现场并开始服务。", NotificationType.ORDER,
                NotificationRelatedType.ORDER, saved.getId());
        return toResponse(saved, operator);
    }

    /** 现场照片：1-3 张，只接受本平台上传接口返回的地址。 */
    private List<String> normalizePhotos(List<String> photos) {
        List<String> trimmed = photos == null ? List.of() : photos.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::trim)
                .toList();
        if (trimmed.isEmpty()) {
            throw new BizException(10001, "开始服务必须上传现场照片");
        }
        if (trimmed.size() > MAX_SERVICE_PHOTOS) {
            throw new BizException(10001, "现场照片最多 " + MAX_SERVICE_PHOTOS + " 张");
        }
        for (String url : trimmed) {
            if (!url.startsWith(UPLOAD_PREFIX)) {
                throw new BizException(10001, "现场照片地址不合法");
            }
        }
        return trimmed;
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse complete(AuthUser operator, Long id) {
        ServiceOrder order = findOrderForUpdate(id);
        requireAccess(operator, order);
        requirePaidBeforeService(order);
        if (order.getStatus() == OrderStatus.IN_SERVICE) {
            requireStaffOrAdmin(operator, order);
            order.setStatus(orderStatusMachine.transit(order.getStatus(), Action.SUBMIT_COMPLETE));
            order.setCompletionSubmittedAt(LocalDateTime.now());
            ServiceOrder saved = orderRepository.save(order);
            writeLog(saved, OrderAction.COMPLETE, OrderStatus.IN_SERVICE, OrderStatus.COMPLETION_PENDING,
                    operatorType(operator), operator.id(), "服务人员提交完成");
            notificationService.send(saved.getUserId(), "服务人员已提交完成",
                    "订单 " + saved.getOrderNo() + " 已提交完成，请确认；24 小时内未确认且无售后争议时自动完成。",
                    NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
            return toResponse(saved, operator);
        }
        if (order.getStatus() != OrderStatus.COMPLETION_PENDING) {
            throw statusError();
        }
        if (!isAdmin(operator) && !order.getUserId().equals(operator.id())) {
            throw new BizException(1003, "订单需由客户确认完成", HttpStatus.FORBIDDEN);
        }
        return finalizeCompletion(order, operatorType(operator), operator.id());
    }

    /** 客户 24 小时未确认且无未结投诉时自动完成。 */
    @Transactional(rollbackFor = Exception.class)
    public int autoConfirmCompletionPendingOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        List<ServiceOrder> candidates = orderRepository
                .findByStatusAndCompletionSubmittedAtBefore(OrderStatus.COMPLETION_PENDING, cutoff);
        int confirmed = 0;
        for (ServiceOrder candidate : candidates) {
            ServiceOrder order = findOrderForUpdate(candidate.getId());
            if (order.getStatus() != OrderStatus.COMPLETION_PENDING
                    || order.getCompletionSubmittedAt() == null
                    || order.getCompletionSubmittedAt().isAfter(cutoff)) {
                continue;
            }
            if (complaintRepository.existsByOrderIdAndStatusIn(order.getId(),
                    Set.of(ComplaintStatus.PENDING, ComplaintStatus.PROCESSING))) {
                continue;
            }
            finalizeCompletion(order, OperatorType.SYSTEM, null);
            confirmed++;
        }
        return confirmed;
    }

    private OrderResponse finalizeCompletion(ServiceOrder order, OperatorType actorType, Long actorId) {
        OrderStatus from = OrderStatus.COMPLETION_PENDING;
        order.setStatus(orderStatusMachine.transit(from, Action.CONFIRM_COMPLETE));
        order.setCompletedAt(LocalDateTime.now());
        if (order.getStaffId() != null) {
            Staff staff = staffRepository.findById(order.getStaffId()).orElse(null);
            if (staff != null) {
                boolean hasOtherOccupied = orderRepository.existsByStaffIdAndStatusInAndIdNot(
                        staff.getId(), OCCUPIED_STATUSES, order.getId());
                if (!hasOtherOccupied && staff.getStatus() == StaffStatus.BOOKED) {
                    staff.setStatus(statusMachine.link(staff.getStatus(), StaffAction.SOLD));
                }
                staff.setServedCount(staff.getServedCount() + 1);
                staffRepository.save(staff);
            }
        }
        itemRepository.incrementSalesCount(order.getItemId());
        ServiceOrder saved = orderRepository.save(order);
        writeLog(saved, OrderAction.COMPLETE, from, OrderStatus.COMPLETED,
                actorType, actorId, actorType == OperatorType.SYSTEM ? "24 小时自动确认" : null);
        log.info("order completed: orderId={}, orderNo={}, actorType={}",
                saved.getId(), saved.getOrderNo(), actorType);
        notificationService.send(saved.getUserId(), "订单已完成",
                "订单 " + saved.getOrderNo() + " 已完成，感谢使用。", NotificationType.ORDER,
                NotificationRelatedType.ORDER, saved.getId());
        // 订单完成影响成交数与取消率，触发对应服务人员评分重算。
        if (saved.getStaffId() != null) {
            staffRepository.findById(saved.getStaffId())
                    .ifPresent(staff -> staffScoreService.recalculate(staff.getUserId(), "订单完成重算"));
        }
        return toResponse(saved);
    }

    /** 定时任务调用：取消超过配置时长仍未确认的订单；已支付的订单同步发起全额退款。 */
    @Transactional(rollbackFor = Exception.class)
    public int cancelTimedOutOrders() {
        int hours = configService.confirmTimeoutHours();
        LocalDateTime deadline = LocalDateTime.now().minusHours(hours);
        String reason = "超过 " + hours + " 小时未确认，系统自动取消";
        List<ServiceOrder> expired = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING_CONFIRM, deadline, PageRequest.of(0, TIMEOUT_BATCH_SIZE));
        int cancelled = 0;
        for (ServiceOrder candidate : expired) {
            // 行锁 + 状态复核，保证并发确认/取消下同一订单只会被取消一次。
            ServiceOrder order = findOrderForUpdate(candidate.getId());
            if (order.getStatus() != OrderStatus.PENDING_CONFIRM
                    || order.getCreatedAt() == null || order.getCreatedAt().isAfter(deadline)) {
                continue;
            }
            order.setStatus(orderStatusMachine.transit(order.getStatus(), Action.CANCEL));
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelledBy(OperatorType.SYSTEM);
            order.setCancelReason(reason);
            ServiceOrder saved = orderRepository.save(order);
            long refunded = refundUnrefunded(saved, "超过确认时限自动取消退款", null);
            writeLog(saved, OrderAction.CANCEL, OrderStatus.PENDING_CONFIRM, OrderStatus.CANCELLED,
                    OperatorType.SYSTEM, null, reason);
            String message = "订单 " + saved.getOrderNo() + " 超过 " + hours + " 小时未确认，已自动取消"
                    + (refunded > 0 ? "并退还款项 " + fenToYuan(refunded) + " 元。" : "。");
            notificationService.send(saved.getUserId(), "订单已自动取消", message, NotificationType.ORDER,
                    NotificationRelatedType.ORDER, saved.getId());
            cancelled++;
        }
        return cancelled;
    }

    /** 服务人员接单后超过支付窗口仍未付款：自动取消并释放人员，不产生取消费。 */
    @Transactional(rollbackFor = Exception.class)
    public int cancelExpiredUnpaidOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(configService.paymentTimeoutMinutes());
        List<ServiceOrder> expired = orderRepository.findByStatusAndAcceptedAtBefore(OrderStatus.CONFIRMED, deadline);
        int cancelled = 0;
        for (ServiceOrder candidate : expired) {
            ServiceOrder order = findOrderForUpdate(candidate.getId());
            if (order.getStatus() != OrderStatus.CONFIRMED
                    || order.getAcceptedAt() == null
                    || order.getAcceptedAt().isAfter(deadline)
                    || paymentRepository.existsByOrderIdAndStatus(order.getId(), PaymentStatus.SUCCESS)) {
                continue;
            }
            order.setStatus(orderStatusMachine.transit(order.getStatus(), Action.CANCEL));
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelledBy(OperatorType.SYSTEM);
            order.setCancelReason("接单后超过 " + configService.paymentTimeoutMinutes() + " 分钟未支付，系统自动取消");
            ServiceOrder saved = orderRepository.save(order);
            releaseStaff(saved.getId(), saved.getStaffId());
            writeLog(saved, OrderAction.CANCEL, OrderStatus.CONFIRMED, OrderStatus.CANCELLED,
                    OperatorType.SYSTEM, null, saved.getCancelReason());
            notificationService.send(saved.getUserId(), "订单已自动取消",
                    "订单 " + saved.getOrderNo() + " 接单后超过支付时限未支付，已自动取消并释放服务人员。",
                    NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
            cancelled++;
        }
        return cancelled;
    }

    /** 服务人员接单邀请超时：邀请失效，订单进入已拒绝并等待客户重选或平台改派。 */
    @Transactional(rollbackFor = Exception.class)
    public int expireWorkerOffers() {
        LocalDateTime now = LocalDateTime.now();
        List<ServiceOrder> expired = orderRepository.findByStatusAndOfferExpiresAtBefore(
                OrderStatus.PENDING_CONFIRM, now);
        int count = 0;
        for (ServiceOrder candidate : expired) {
            ServiceOrder order = findOrderForUpdate(candidate.getId());
            if (order.getStatus() != OrderStatus.PENDING_CONFIRM
                    || order.getOfferExpiresAt() == null
                    || order.getOfferExpiresAt().isAfter(now)) {
                continue;
            }
            order.setStatus(orderStatusMachine.transit(order.getStatus(), Action.REJECT));
            order.setCancelledAt(now);
            order.setCancelledBy(OperatorType.SYSTEM);
            order.setCancelReason("服务人员未在 " + configService.workerOfferTimeoutMinutes()
                    + " 分钟内确认接单，邀请已失效");
            order.setOfferExpiresAt(null);
            ServiceOrder saved = orderRepository.save(order);
            long refunded = refundUnrefunded(saved, "接单邀请失效自动退款", null);
            writeLog(saved, OrderAction.REJECT, OrderStatus.PENDING_CONFIRM, OrderStatus.REJECTED,
                    OperatorType.SYSTEM, null, saved.getCancelReason());
            String message = "订单 " + saved.getOrderNo() + " 未被及时确认，请重新选择服务人员或取消后重新下单"
                    + (refunded > 0 ? "；已支付的 " + fenToYuan(refunded) + " 元已发起退款。" : "。");
            notificationService.send(saved.getUserId(), "服务人员接单邀请已超时",
                    message, NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
            count++;
        }
        return count;
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderResponse reschedule(AuthUser operator, Long id, LocalDateTime newStart) {
        ServiceOrder order = findOrderForUpdate(id);
        requireOwner(order, operator.id());
        LocalDateTime now = LocalDateTime.now();
        if (!ACTIVE_STATUSES.contains(order.getStatus()) || !order.getServiceStartAt().isAfter(now)) {
            throw statusError();
        }
        int rescheduleCutoff = configService.rescheduleMinMinutes();
        if (order.getServiceStartAt().isBefore(now.plusMinutes(rescheduleCutoff))) {
            throw new BizException(80002, "距服务开始不足 " + rescheduleCutoff + " 分钟，不可自助改约，请联系客服",
                    HttpStatus.CONFLICT);
        }
        assertWithinBookingWindow(newStart);
        assertSlotAligned(newStart);
        LocalDateTime oldStart = order.getServiceStartAt();
        ServiceItem item = itemRepository.findById(order.getItemId())
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        // 与创建订单口径一致：改约后的时间不能与该客户其他进行中订单重叠
        List<ServiceOrder> otherActiveOrders = orderRepository
                .findByUserIdAndStatusIn(order.getUserId(), ACTIVE_STATUSES).stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .toList();
        LocalDateTime newEnd = endTime(item, order.getQuantity(), newStart);
        assertNoTimeConflict(otherActiveOrders, newStart, newEnd);
        // 已指派人员的订单改约时，同样要落在该人员可约时段内且不与其其他订单冲突
        if (order.getStaffId() != null) {
            staffRepository.findByIdForUpdate(order.getStaffId());
            scheduleService.validateBooking(order.getStaffId(), newStart, newEnd, order.getId());
        }
        order.setServiceStartAt(newStart);
        order.setServiceEndAt(endTime(item, order.getQuantity(), newStart));
        ServiceOrder saved = saveGuardingSlot(order);
        writeRescheduleLog(saved, oldStart, newStart, operator.id());
        notificationService.send(saved.getUserId(), "改约提醒",
                "订单 " + saved.getOrderNo() + " 的上门时间已调整。", NotificationType.RESCHEDULE,
                NotificationRelatedType.ORDER, saved.getId());
        notifyStaff(saved, "订单改约提醒",
                "订单 " + saved.getOrderNo() + " 的上门时间已调整为 "
                        + saved.getServiceStartAt() + "，请确认新的履约安排。");
        return toResponse(saved, operator);
    }

    /** 改派：服务开始前可重新指派人员并回到待确认，已支付状态保持不变。 */
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse reassign(AuthUser operator, Long id, Long staffId) {
        ServiceOrder order = findOrderForUpdate(id);
        if (order.getStatus() != OrderStatus.PENDING_CONFIRM
                && order.getStatus() != OrderStatus.REJECTED
                && order.getStatus() != OrderStatus.CONFIRMED) {
            throw statusError();
        }
        ServiceItem item = itemRepository.findById(order.getItemId())
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        Staff newStaff = requireBookableStaff(staffId, item.getCategoryId());
        staffRepository.findByIdForUpdate(newStaff.getId())
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
        scheduleService.validateBookingForAdmin(newStaff.getId(), order.getServiceStartAt(),
                order.getServiceEndAt(), order.getId());
        OrderStatus from = order.getStatus();
        Long oldStaffId = order.getStaffId();
        if (from == OrderStatus.CONFIRMED) {
            releaseStaff(order.getId(), oldStaffId);
        }
        order.setStatus(orderStatusMachine.transit(from, Action.REASSIGN));
        order.setStaffId(newStaff.getId());
        order.setOfferExpiresAt(LocalDateTime.now().plusMinutes(configService.workerOfferTimeoutMinutes()));
        order.setCancelledAt(null);
        order.setCancelledBy(null);
        order.setCancelReason(null);
        order.setAcceptedAt(null);
        ServiceOrder saved = saveGuardingSlot(order);
        writeReassignLog(saved, from, oldStaffId, newStaff.getId(), operator.id(), "改派给 " + newStaff.getName());
        if (oldStaffId != null && !oldStaffId.equals(newStaff.getId())) {
            staffRepository.findById(oldStaffId).ifPresent(oldStaff ->
                    notificationService.send(oldStaff.getUserId(), "订单已改派",
                            "订单 " + saved.getOrderNo() + " 已由平台改派给其他服务人员。",
                            NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId()));
        }
        notificationService.send(newStaff.getUserId(), "您有新的派单邀请",
                "订单 " + saved.getOrderNo() + " 已由平台指派给您，请及时确认接单。",
                NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
        notificationService.send(saved.getUserId(), "订单服务人员已调整",
                "订单 " + saved.getOrderNo() + " 已改派给 " + newStaff.getName() + "，等待其接单确认。",
                NotificationType.ORDER, NotificationRelatedType.ORDER, saved.getId());
        return toResponse(saved, operator);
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
    private Staff requireBookableStaff(Long staffId, Long categoryId) {
        Staff staff = requireStaff(staffId);
        if (Boolean.TRUE.equals(staff.getBlockedFlag())
                || staff.getStatus() == StaffStatus.PENDING_REVIEW
                || staff.getStatus() == StaffStatus.REJECTED) {
            throw new BizException(70001, "服务人员不可接单", HttpStatus.NOT_FOUND);
        }
        qualificationService.requireSupports(staff.getId(), categoryId);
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
        // 只有该人员不存在任何其他占用时段（已确认/服务中/待确认完成）的订单时才释放。
        boolean hasOtherOccupied = orderRepository.existsByStaffIdAndStatusInAndIdNot(
                staffId, OCCUPIED_STATUSES, orderId);
        if (hasOtherOccupied) {
            return;
        }
        staffRepository.findById(staffId).ifPresent(staff -> {
            if (staff.getStatus() == StaffStatus.BOOKED) {
                staff.setStatus(statusMachine.link(staff.getStatus(), StaffAction.RELEASE));
                staffRepository.save(staff);
            }
        });
    }

    /** 已支付是开始和完成服务的前置业务条件，不能只依赖前端隐藏按钮。 */
    private void requirePaidBeforeService(ServiceOrder order) {
        if (!paymentRepository.existsByOrderIdAndStatus(order.getId(), PaymentStatus.SUCCESS)) {
            throw new BizException(80002, "订单尚未支付，不能开始或完成服务", HttpStatus.CONFLICT);
        }
    }

    /** 订单关键变更同时通知已指派人员；历史未指派订单不发送。 */
    private void notifyStaff(ServiceOrder order, String title, String content) {
        if (order.getStaffId() == null) {
            return;
        }
        staffRepository.findById(order.getStaffId()).ifPresent(staff ->
                notificationService.send(staff.getUserId(), title, content,
                        NotificationType.ORDER, NotificationRelatedType.ORDER, order.getId()));
    }

    /**
     * 接单成功后，自动取消同一服务人员、完整服务时段重叠的其他待确认订单。
     * 不同服务人员或不同客户同项目同时段的订单互不影响。
     */
    private void cancelCompetingPendingOrders(ServiceOrder confirmed) {
        if (confirmed.getStaffId() == null) {
            return;
        }
        List<ServiceOrder> pending = orderRepository.findByStaffIdAndStatusInAndServiceStartAtBetween(
                confirmed.getStaffId(), List.of(OrderStatus.PENDING_CONFIRM),
                confirmed.getServiceStartAt().minusDays(1), confirmed.getServiceStartAt().plusDays(2));
        for (ServiceOrder other : pending) {
            if (other.getId().equals(confirmed.getId())
                    || !overlaps(other.getServiceStartAt(), other.getServiceEndAt(),
                    confirmed.getServiceStartAt(), confirmed.getServiceEndAt())) {
                continue;
            }
            OrderStatus from = other.getStatus();
            other.setStatus(orderStatusMachine.transit(from, Action.CANCEL));
            other.setCancelledAt(LocalDateTime.now());
            other.setCancelledBy(OperatorType.SYSTEM);
            other.setCancelReason("该服务人员在所选时段已确认其他订单，系统自动取消");
            orderRepository.save(other);
            writeLog(other, OrderAction.CANCEL, from, OrderStatus.CANCELLED, OperatorType.SYSTEM, null,
                    other.getCancelReason());
            notificationService.send(other.getUserId(), "订单已自动取消",
                    "订单 " + other.getOrderNo() + " 因所选服务人员在该时段已有其他订单，已自动取消，请重新选择人员或时段。",
                    NotificationType.ORDER, NotificationRelatedType.ORDER, other.getId());
        }
    }

    /** 校验服务人员在完整 [start, end) 时段内没有其他已占用订单。 */
    private void validateStaffIntervalAvailable(Long staffId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        List<ServiceOrder> occupied = orderRepository.findByStaffIdAndStatusInAndServiceStartAtBetween(
                staffId, OCCUPIED_STATUSES, start.minusDays(1), end.plusDays(1));
        boolean conflict = occupied.stream()
                .filter(other -> !other.getId().equals(excludeId))
                .anyMatch(other -> overlaps(other.getServiceStartAt(), other.getServiceEndAt(), start, end));
        if (conflict) {
            throw new BizException(80002, "该服务人员此时段已被其他订单占用，无法接单", HttpStatus.CONFLICT);
        }
    }

    private boolean overlaps(LocalDateTime aStart, LocalDateTime aEnd, LocalDateTime bStart, LocalDateTime bEnd) {
        LocalDateTime firstEnd = aEnd == null ? aStart.plusMinutes(30) : aEnd;
        return bStart.isBefore(firstEnd) && aStart.isBefore(bEnd);
    }

    private ServiceOrder saveGuardingSlot(ServiceOrder order) {
        return orderRepository.saveAndFlush(order);
    }

    /**
     * 取消试算：待确认订单始终免费可取消（即使已过预约开始时间）；
     * 已确认未开始按「免费窗 + 违约金比例、单笔上限」计算；
     * 已取消/已拒绝但仍有未退款项时仅支持退还剩余金额；已完成、服务中的订单不可取消。
     */
    private CancelQuoteResponse quote(ServiceOrder order) {
        long paid = paidFen(order.getId());
        long refunded = order.getRefundedFen() == null ? 0 : order.getRefundedFen();
        long unrefunded = Math.max(0, paid - refunded);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return new CancelQuoteResponse(false, 0, 0, "已完成订单不支持取消与退款，如有问题请提交投诉");
        }
        if (order.getStatus() == OrderStatus.PENDING_CONFIRM) {
            return new CancelQuoteResponse(true, 0, unrefunded,
                    "待确认订单取消不收费" + refundHint(unrefunded));
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.REJECTED) {
            if (unrefunded > 0) {
                return new CancelQuoteResponse(true, 0, unrefunded,
                        "订单已关闭，可退还剩余已付金额" + refundHint(unrefunded));
            }
            return new CancelQuoteResponse(false, 0, 0, "当前订单状态不可取消");
        }
        if (order.getStatus() == OrderStatus.IN_SERVICE) {
            return new CancelQuoteResponse(false, 0, 0, "服务已开始，不可取消，如有问题请提交投诉");
        }
        if (!order.getServiceStartAt().isAfter(LocalDateTime.now())) {
            return new CancelQuoteResponse(false, 0, 0, "服务已开始，不可取消");
        }
        int freeHours = configService.cancelFreeHours();
        if (order.getServiceStartAt().isAfter(LocalDateTime.now().plusHours(freeHours))) {
            return new CancelQuoteResponse(true, 0, unrefunded,
                    "距服务开始 " + freeHours + " 小时以上取消不收费" + refundHint(unrefunded));
        }
        int fee = calculateCancelFee(unrefunded);
        long refundable = Math.max(0, unrefunded - fee);
        String rule = "距服务开始不足 " + freeHours + " 小时，按未退实付金额 "
                + percent(configService.cancelFeeRate()) + " 收取取消费（单笔上限 "
                + fenToYuan(configService.cancelFeeCapFen()) + " 元）" + refundHint(refundable);
        return new CancelQuoteResponse(true, fee, refundable, rule);
    }

    /** 取消费 = 未退实付金额 × 比例（四舍五入到分），受单笔上限约束；未支付不收费。 */
    private int calculateCancelFee(long unrefundedFen) {
        if (unrefundedFen <= 0) {
            return 0;
        }
        long fee = BigDecimal.valueOf(unrefundedFen)
                .multiply(configService.cancelFeeRate())
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
        int cap = configService.cancelFeeCapFen();
        if (cap > 0 && fee > cap) {
            fee = cap;
        }
        return (int) Math.min(fee, Integer.MAX_VALUE);
    }

    /** 订单已成功支付的金额合计（通常只有一笔）。 */
    private long paidFen(Long orderId) {
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                .mapToLong(OrderPayment::getAmountFen)
                .sum();
    }

    private PaymentChannel latestSuccessChannel(Long orderId) {
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                .map(OrderPayment::getChannel)
                .findFirst()
                .orElse(null);
    }

    /**
     * 取消订单自动退款：以最近一笔成功支付为退款来源，生成退款单并回写订单已退金额。
     *
     * @return 本次退款金额（分）
     */
    private long applyCancellationRefund(ServiceOrder order, CancelQuoteResponse quote, Long operatorId) {
        if (quote.refundableFen() <= 0) {
            return 0L;
        }
        String reason = quote.cancelFeeFen() > 0
                ? CANCEL_FEE_REASON + "（已扣取消费 " + fenToYuan(quote.cancelFeeFen()) + " 元）"
                : CANCEL_FEE_REASON;
        var refund = refundService.issueRefund(order, quote.refundableFen(), reason, operatorId);
        return refund == null ? 0L : refund.getAmountFen();
    }

    /** 订单被拒绝、超时或邀请失效时，将剩余未退金额全额退还。 */
    private long refundUnrefunded(ServiceOrder order, String reason, Long operatorId) {
        long paid = paidFen(order.getId());
        long refunded = order.getRefundedFen() == null ? 0L : order.getRefundedFen();
        long unrefunded = Math.max(0L, paid - refunded);
        if (unrefunded <= 0) {
            return 0L;
        }
        var refund = refundService.issueRefund(order, unrefunded, reason, operatorId);
        return refund == null ? 0L : refund.getAmountFen();
    }

    /** 下单/改约时间窗：不早于「现在 + 最晚提前量」，不晚于「今天 + 可提前预约天数」。 */
    private void assertWithinBookingWindow(LocalDateTime start) {
        LocalDateTime now = LocalDateTime.now();
        int minLead = configService.minLeadMinutes();
        if (start.isBefore(now.plusMinutes(minLead))) {
            throw new BizException(80002, "距服务开始不足 " + minLead + " 分钟，请选择更晚的上门时间",
                    HttpStatus.CONFLICT);
        }
        int advanceDays = configService.advanceDays();
        if (start.toLocalDate().isAfter(now.toLocalDate().plusDays(advanceDays))) {
            throw new BizException(80002, "最多只能预约 " + advanceDays + " 天内的服务",
                    HttpStatus.CONFLICT);
        }
    }

    private String refundHint(long refundableFen) {
        return refundableFen > 0 ? "，可退 " + fenToYuan(refundableFen) + " 元" : "";
    }

    private String percent(BigDecimal rate) {
        return rate.movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    private String fenToYuan(long fen) {
        return BigDecimal.valueOf(fen).movePointLeft(2).stripTrailingZeros().toPlainString();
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

    private LocalDateTime endTime(ServiceItem item, Integer quantity, LocalDateTime start) {
        int qty = quantity == null || quantity <= 0 ? 1 : quantity;
        return start.plusMinutes(pricingService.calculate(item, qty).durationMinutes());
    }

    /** 预约开始时间需按平台时段粒度对齐（整分、整秒）。 */
    private void assertSlotAligned(LocalDateTime start) {
        int slotMinutes = configService.slotMinutes();
        if (start.getSecond() != 0 || start.getNano() != 0 || start.getMinute() % slotMinutes != 0) {
            throw new BizException(80002, "上门时间需按 " + slotMinutes + " 分钟时段选择", HttpStatus.CONFLICT);
        }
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
        return toPageResult(page, null);
    }

    private PageResult<OrderResponse> toPageResult(Page<ServiceOrder> page, AuthUser viewer) {
        Set<Long> staffIds = page.getContent().stream()
                .map(ServiceOrder::getStaffId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = staffIds.isEmpty()
                ? Map.of()
                : staffRepository.findAllById(staffIds).stream()
                        .collect(Collectors.toMap(Staff::getId, Staff::getName, (left, right) -> left));
        return PageResult.from(page, order -> toResponse(order,
                order.getStaffId() == null ? null : names.get(order.getStaffId()), viewer));
    }

    private String staffName(Long staffId) {
        return staffId == null ? null : staffRepository.findById(staffId).map(Staff::getName).orElse(null);
    }

    /** 前端按 paid 判断是否显示支付和允许开始服务；金额与渠道均来自后端成功支付单。 */
    private OrderResponse toResponse(ServiceOrder order) {
        return toResponse(order, staffName(order.getStaffId()), null);
    }

    private OrderResponse toResponse(ServiceOrder order, String staffName) {
        return toResponse(order, staffName, null);
    }

    private OrderResponse toResponse(ServiceOrder order, AuthUser viewer) {
        return toResponse(order, staffName(order.getStaffId()), viewer);
    }

    /**
     * 电话可见性：客户始终可见自己的联系电话；服务人员在支付成功且服务处于
     * 已确认/服务中时可看客户电话；客户在同一状态下可看服务人员电话。
     * 管理员因运营处置可看双方电话，订单完成或取消后用户侧隐藏对方号码。
     */
    private OrderResponse toResponse(ServiceOrder order, String staffName, AuthUser viewer) {
        OrderPayment paid = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                .findFirst()
                .orElse(null);
        boolean paidSuccess = paid != null;
        Staff staff = order.getStaffId() == null
                ? null : staffRepository.findById(order.getStaffId()).orElse(null);
        String staffPhone = staff == null ? null : staff.getPhone();
        if (viewer == null) {
            return OrderResponse.from(order, staffName, staffPhone, paidSuccess,
                    paid == null ? null : paid.getChannel(), order.getContactPhone());
        }
        boolean admin = isAdmin(viewer);
        boolean customer = order.getUserId().equals(viewer.id());
        boolean assignedStaff = viewer.role() == UserRole.STAFF && staff != null
                && staff.getUserId().equals(viewer.id());
        boolean activeContact = paidSuccess
                && (order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.IN_SERVICE);
        String contactPhone = admin || customer || (assignedStaff && activeContact)
                ? order.getContactPhone() : null;
        String visibleStaffPhone = admin || (customer && activeContact) ? staffPhone : null;
        return OrderResponse.from(order, staffName, visibleStaffPhone, paidSuccess,
                paid == null ? null : paid.getChannel(), contactPhone);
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
