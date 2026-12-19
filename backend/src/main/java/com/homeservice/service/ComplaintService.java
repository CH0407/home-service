package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.ComplaintCreateRequest;
import com.homeservice.dto.request.ComplaintHandleRequest;
import com.homeservice.dto.response.ComplaintResponse;
import com.homeservice.entity.Complaint;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.CompensationType;
import com.homeservice.entity.enums.ComplaintStatus;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.PaymentStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.ComplaintRepository;
import com.homeservice.repository.OrderPaymentRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 投诉工单：已完成订单不允许退款，售后由客户提交投诉，客服给出解决方案与补偿方式。
 *
 * <p>补偿方式限定为线上现金红包 / 优惠券并记录金额，不提供线下转账入口。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ComplaintService {

    private static final TypeReference<List<String>> IMAGE_LIST = new TypeReference<>() {
    };
    /** 已完成 / 处理中的投诉不允许重复提交。 */
    private static final Set<ComplaintStatus> OPEN_STATUSES =
            Set.of(ComplaintStatus.PENDING, ComplaintStatus.PROCESSING);
    private static final String IMAGE_PREFIX = "/uploads/";
    private static final int MAX_IMAGES = 3;

    private final ComplaintRepository complaintRepository;
    private final ServiceOrderRepository orderRepository;
    private final OrderPaymentRepository paymentRepository;
    private final StaffRepository staffRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final JsonMapper jsonMapper;

    /** 客户提交投诉：仅限本人已完成订单，或已取消且已支付（扣了取消费）的订单。 */
    @Transactional(rollbackFor = Exception.class)
    public ComplaintResponse create(AuthUser operator, Long orderId, ComplaintCreateRequest request) {
        if (operator.role() == UserRole.ADMIN || operator.role() == UserRole.SUPER_ADMIN) {
            throw new BizException(1003, "管理员不参与投诉提交", HttpStatus.FORBIDDEN);
        }
        ServiceOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(80001, "订单不存在", HttpStatus.NOT_FOUND));
        if (!order.getUserId().equals(operator.id())) {
            throw new BizException(80005, "无权投诉该订单", HttpStatus.FORBIDDEN);
        }
        if (!isComplaintable(order)) {
            throw new BizException(80002, "仅已完成订单或已取消且已支付的订单可发起投诉", HttpStatus.CONFLICT);
        }
        if (complaintRepository.existsByOrderIdAndStatusIn(orderId, OPEN_STATUSES)) {
            throw new BizException(80002, "该订单已有处理中的投诉，请等待客服处理", HttpStatus.CONFLICT);
        }

        Complaint complaint = new Complaint();
        complaint.setOrderId(orderId);
        complaint.setUserId(operator.id());
        complaint.setStaffId(order.getStaffId());
        complaint.setType(request.type());
        complaint.setDescription(request.description().trim());
        complaint.setImages(writeImages(normalizeImages(request.images())));
        complaint.setStatus(ComplaintStatus.PENDING);
        complaint.setCompensationType(CompensationType.NONE);
        complaint.setCompensationAmountFen(0L);
        Complaint saved = complaintRepository.save(complaint);

        notificationService.send(operator.id(), "投诉已提交",
                "订单 " + order.getOrderNo() + " 的投诉已受理，客服会在 24 小时内联系您。",
                NotificationType.ORDER, NotificationRelatedType.COMPLAINT, saved.getId());
        return toResponse(saved, order);
    }

    /** 客户查看本人投诉记录。 */
    public PageResult<ComplaintResponse> listMine(AuthUser operator, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return toPageResult(complaintRepository.findByUserIdOrderByCreatedAtDesc(operator.id(), pageable));
    }

    /** 管理端分页查询投诉工单，可按状态筛选。 */
    public PageResult<ComplaintResponse> listAll(ComplaintStatus status, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Complaint> complaints = status == null
                ? complaintRepository.findAllByOrderByCreatedAtDesc(pageable)
                : complaintRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return toPageResult(complaints);
    }

    /** 客服处理投诉：必须填写解决方案，红包 / 优惠券补偿必须记录金额。 */
    @Transactional(rollbackFor = Exception.class)
    public ComplaintResponse handle(AuthUser operator, Long id, ComplaintHandleRequest request) {
        if (request.status() == ComplaintStatus.PENDING) {
            throw new BizException(10001, "处理结果只能是处理中、已解决或已关闭");
        }
        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new BizException(40400, "投诉不存在", HttpStatus.NOT_FOUND));
        if (complaint.getStatus() == ComplaintStatus.RESOLVED || complaint.getStatus() == ComplaintStatus.CLOSED) {
            throw new BizException(80002, "该投诉已处理完毕", HttpStatus.CONFLICT);
        }
        long amount = request.compensationAmountFen() == null ? 0L : request.compensationAmountFen();
        if (request.compensationType() == CompensationType.NONE) {
            // 不补偿时金额必须为 0，避免残留金额与补偿方式不一致
            amount = 0L;
        } else if (amount <= 0) {
            throw new BizException(10001, "红包或优惠券补偿必须填写大于 0 的补偿金额");
        }

        complaint.setStatus(request.status());
        complaint.setSolution(request.solution().trim());
        complaint.setCompensationType(request.compensationType());
        complaint.setCompensationAmountFen(amount);
        complaint.setHandlerId(operator.id());
        complaint.setHandledAt(request.status() == ComplaintStatus.PROCESSING ? null : java.time.LocalDateTime.now());
        Complaint saved = complaintRepository.save(complaint);

        String compensation = request.compensationType() == CompensationType.NONE
                ? "无补偿"
                : (request.compensationType() == CompensationType.RED_PACKET ? "现金红包" : "优惠券")
                        + " " + fenToYuan(amount) + " 元";
        auditLogService.record(operator, "COMPLAINT", "HANDLE", "COMPLAINT", saved.getId(),
                "投诉处理：" + saved.getStatus() + "，方案：" + saved.getSolution() + "，补偿：" + compensation);
        notificationService.send(saved.getUserId(), "投诉处理进展",
                "订单投诉已更新为「" + statusText(saved.getStatus()) + "」：" + saved.getSolution()
                        + "（补偿：" + compensation + "）",
                NotificationType.ORDER, NotificationRelatedType.COMPLAINT, saved.getId());
        ServiceOrder order = orderRepository.findById(saved.getOrderId()).orElse(null);
        return toResponse(saved, order);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private boolean isComplaintable(ServiceOrder order) {
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return true;
        }
        return order.getStatus() == OrderStatus.CANCELLED
                && paymentRepository.existsByOrderIdAndStatus(order.getId(), PaymentStatus.SUCCESS);
    }

    /** 图片只允许使用本平台上传接口返回的地址，最多 3 张。 */
    private List<String> normalizeImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        List<String> trimmed = images.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::trim)
                .toList();
        if (trimmed.size() > MAX_IMAGES) {
            throw new BizException(10001, "证据图片最多 " + MAX_IMAGES + " 张");
        }
        for (String url : trimmed) {
            if (!url.startsWith(IMAGE_PREFIX)) {
                throw new BizException(10001, "证据图片地址不合法");
            }
        }
        return trimmed;
    }

    private String writeImages(List<String> images) {
        return images.isEmpty() ? null : jsonMapper.writeValueAsString(images);
    }

    private List<String> readImages(String images) {
        if (images == null || images.isBlank()) {
            return List.of();
        }
        return jsonMapper.readValue(images, IMAGE_LIST);
    }

    private PageResult<ComplaintResponse> toPageResult(Page<Complaint> page) {
        Map<Long, String> orderNos = orderNos(page.getContent());
        Map<Long, String> staffNames = staffNames(page.getContent());
        return PageResult.from(page, complaint -> ComplaintResponse.from(complaint,
                orderNos.get(complaint.getOrderId()),
                complaint.getStaffId() == null ? null : staffNames.get(complaint.getStaffId()),
                readImages(complaint.getImages())));
    }

    private ComplaintResponse toResponse(Complaint complaint, ServiceOrder order) {
        String staffName = complaint.getStaffId() == null ? null
                : staffRepository.findById(complaint.getStaffId()).map(Staff::getName).orElse(null);
        return ComplaintResponse.from(complaint, order == null ? null : order.getOrderNo(), staffName,
                readImages(complaint.getImages()));
    }

    private Map<Long, String> orderNos(List<Complaint> complaints) {
        List<Long> ids = complaints.stream().map(Complaint::getOrderId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return orderRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(ServiceOrder::getId, ServiceOrder::getOrderNo, (left, right) -> left));
    }

    private Map<Long, String> staffNames(List<Complaint> complaints) {
        List<Long> ids = complaints.stream().map(Complaint::getStaffId).filter(id -> id != null).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return staffRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Staff::getId, Staff::getName, (left, right) -> left));
    }

    private String statusText(ComplaintStatus status) {
        return switch (status) {
            case PENDING -> "待处理";
            case PROCESSING -> "处理中";
            case RESOLVED -> "已解决";
            case CLOSED -> "已关闭";
        };
    }

    private String fenToYuan(long fen) {
        return java.math.BigDecimal.valueOf(fen).movePointLeft(2).stripTrailingZeros().toPlainString();
    }
}
