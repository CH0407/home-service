package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.ServiceItemRequest;
import com.homeservice.dto.response.ItemResponse;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.NotificationRelatedType;
import com.homeservice.entity.enums.NotificationType;
import com.homeservice.entity.enums.PricingType;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ItemStatusMachine.ItemAction;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 服务项目发布审核流：服务人员建草稿/提交，管理员审核。
 * 所有状态变更均通过 {@link ItemStatusMachine}。
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(ItemWorkflowService.class);
    private static final String TARGET_TYPE = "SERVICE_ITEM";

    private final ServiceItemRepository itemRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final StaffRepository staffRepository;
    private final ItemStatusMachine statusMachine;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final StaffQualificationService qualificationService;

    /** 服务人员新建草稿。 */
    @Transactional
    public ItemResponse createDraft(AuthUser operator, ServiceItemRequest request) {
        Staff staff = requireStaff(operator);
        ServiceCategory category = requireCategory(request.categoryId());
        qualificationService.requireSupports(staff.getId(), category.getId());
        if (itemRepository.existsByCategoryIdAndName(request.categoryId(), request.name().trim())) {
            throw new BizException(60004, "同分类下项目名称重复", HttpStatus.CONFLICT);
        }

        ServiceItem item = new ServiceItem();
        applyRequest(item, request);
        item.setStatus(ServiceItemStatus.DRAFT);
        item.setOwnerStaffId(staff.getId());
        item.setSalesCount(0);
        return ItemResponse.from(itemRepository.save(item), category.getName());
    }

    /** 服务人员修改自己的草稿或已驳回项目。 */
    @Transactional
    public ItemResponse updateDraft(AuthUser operator, Long id, ServiceItemRequest request) {
        Staff staff = requireStaff(operator);
        ServiceItem item = requireOwnedItem(id, staff.getId());
        if (item.getStatus() != ServiceItemStatus.DRAFT && item.getStatus() != ServiceItemStatus.REJECTED) {
            throw new BizException(2001, "当前状态不允许修改：" + item.getStatus(), HttpStatus.CONFLICT);
        }
        ServiceCategory category = requireCategory(request.categoryId());
        qualificationService.requireSupports(staff.getId(), category.getId());
        if (itemRepository.existsByCategoryIdAndNameAndIdNot(request.categoryId(), request.name().trim(), id)) {
            throw new BizException(60004, "同分类下项目名称重复", HttpStatus.CONFLICT);
        }

        applyRequest(item, request);
        return ItemResponse.from(itemRepository.save(item), category.getName());
    }

    /** 服务人员提交审核：草稿/已驳回 → 待审核。 */
    @Transactional
    public ItemResponse submit(AuthUser operator, Long id) {
        Staff staff = requireStaff(operator);
        ServiceItem item = requireOwnedItem(id, staff.getId());
        item.setStatus(statusMachine.transit(item.getStatus(), ItemAction.SUBMIT));
        item.setSubmittedAt(LocalDateTime.now());
        item.setRejectReason(null);
        return ItemResponse.from(itemRepository.save(item), categoryName(item.getCategoryId()));
    }

    /** 服务人员查看自己创建的项目，最新的在前。 */
    public PageResult<ItemResponse> listMine(AuthUser operator, ServiceItemStatus status, String category,
                                             Long categoryId, String keyword, Integer page, Integer pageSize) {
        Staff staff = requireStaff(operator);
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<ServiceItem> items = itemRepository.searchByOwner(staff.getId(), status,
                resolveCategoryId(category, categoryId), blankToNull(keyword), pageable);
        return toPageResult(items);
    }

    /** 管理员待审核列表，按提交时间从早到晚排队。 */
    public PageResult<ItemResponse> listPending(String category, Long categoryId, String keyword,
                                                Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize,
                Sort.by(Sort.Order.asc("submittedAt"), Sort.Order.asc("id")));
        Page<ServiceItem> items = itemRepository.search(ServiceItemStatus.PENDING_REVIEW,
                resolveCategoryId(category, categoryId), blankToNull(keyword), pageable);
        return toPageResult(items);
    }

    /** 管理员审核通过：待审核 → 上架。 */
    @Transactional
    public ItemResponse approve(AuthUser operator, Long id) {
        ServiceItem item = requireItem(id);
        item.setStatus(statusMachine.transit(item.getStatus(), ItemAction.APPROVE));
        item.setRejectReason(null);
        item.setReviewedAt(LocalDateTime.now());
        item.setReviewedBy(operator.id());
        ServiceItem saved = itemRepository.save(item);
        auditLogService.record(operator, "ITEM", "AUDIT", TARGET_TYPE, id, "审核通过");
        notifyOwner(saved, "服务项目审核通过",
                "你提交的服务项目「" + saved.getName() + "」已通过审核并上架。");
        log.info("item approved: itemId={}, operatorId={}", id, operator.id());
        return ItemResponse.from(saved, categoryName(saved.getCategoryId()));
    }

    /** 管理员审核驳回：待审核 → 已驳回，理由必填。 */
    @Transactional
    public ItemResponse reject(AuthUser operator, Long id, String reason) {
        ServiceItem item = requireItem(id);
        item.setStatus(statusMachine.transit(item.getStatus(), ItemAction.REJECT));
        item.setRejectReason(reason.trim());
        item.setReviewedAt(LocalDateTime.now());
        item.setReviewedBy(operator.id());
        ServiceItem saved = itemRepository.save(item);
        auditLogService.record(operator, "ITEM", "AUDIT", TARGET_TYPE, id, "审核驳回：" + reason.trim());
        notifyOwner(saved, "服务项目审核未通过",
                "你提交的服务项目「" + saved.getName() + "」未通过审核：" + reason.trim());
        log.info("item rejected: itemId={}, operatorId={}", id, operator.id());
        return ItemResponse.from(saved, categoryName(saved.getCategoryId()));
    }

    /** 审核结果通知项目所属服务人员（仅服务人员提交的项目有归属人）。 */
    private void notifyOwner(ServiceItem item, String title, String content) {
        if (item.getOwnerStaffId() == null) {
            return;
        }
        staffRepository.findById(item.getOwnerStaffId()).ifPresent(staff ->
                notificationService.send(staff.getUserId(), title, content,
                        NotificationType.AUDIT, NotificationRelatedType.SERVICE_ITEM, item.getId()));
    }

    private Staff requireStaff(AuthUser operator) {
        if (operator == null || operator.role() != UserRole.STAFF) {
            throw new BizException(1003, "仅服务人员可发布服务项目", HttpStatus.FORBIDDEN);
        }
        return staffRepository.findByUserId(operator.id())
                .orElseThrow(() -> new BizException(1003, "服务人员档案不存在", HttpStatus.FORBIDDEN));
    }

    private ServiceItem requireItem(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
    }

    private ServiceItem requireOwnedItem(Long id, Long staffId) {
        ServiceItem item = requireItem(id);
        if (!staffId.equals(item.getOwnerStaffId())) {
            throw new BizException(1003, "无权限操作该项目", HttpStatus.FORBIDDEN);
        }
        return item;
    }

    private ServiceCategory requireCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BizException(60001, "服务分类不存在", HttpStatus.NOT_FOUND));
    }

    private void applyRequest(ServiceItem item, ServiceItemRequest request) {
        String unit = request.unit().trim();
        PricingType pricingType = request.pricingType() == null
                ? inferPricingType(unit) : request.pricingType();
        int min = request.minQuantity() == null ? 1 : request.minQuantity();
        int max = request.maxQuantity() == null ? defaultMax(pricingType) : request.maxQuantity();
        if (max < min) {
            throw new BizException(10001, "最大数量不能小于最小数量");
        }
        item.setCategoryId(request.categoryId());
        item.setName(request.name().trim());
        item.setSummary(request.summary());
        item.setPriceFen(request.priceFen());
        item.setUnit(unit);
        item.setPricingType(pricingType);
        item.setMinQuantity(min);
        item.setMaxQuantity(max);
        item.setAreaPerHour(pricingType == PricingType.AREA
                ? (request.areaPerHour() == null ? 50 : request.areaPerHour()) : null);
        item.setExtraDurationMinutes(pricingType == PricingType.PIECE
                ? (request.extraDurationMinutes() == null ? 30 : request.extraDurationMinutes()) : 0);
        item.setDurationMinutes(request.durationMinutes());
        item.setDescription(request.description());
        item.setCoverUrl(request.coverUrl());
    }

    private PricingType inferPricingType(String unit) {
        return switch (unit) {
            case "小时" -> PricingType.HOURLY;
            case "平方米" -> PricingType.AREA;
            case "件" -> PricingType.PIECE;
            case "天", "月" -> PricingType.QUOTE;
            default -> PricingType.FIXED;
        };
    }

    private int defaultMax(PricingType type) {
        return switch (type) {
            case FIXED -> 5;
            case HOURLY -> 12;
            case AREA -> 1000;
            case PIECE -> 20;
            case QUOTE -> 1;
        };
    }

    /** 前端同时支持分类名称与分类 ID；名称无法匹配时用 -1 保证查空。 */
    private Long resolveCategoryId(String category, Long categoryId) {
        if (categoryId != null) {
            return categoryId;
        }
        if (category == null || category.isBlank()) {
            return null;
        }
        return categoryRepository.findByName(category.trim()).map(ServiceCategory::getId).orElse(-1L);
    }

    private PageResult<ItemResponse> toPageResult(Page<ServiceItem> page) {
        Map<Long, String> names = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName,
                        (left, right) -> left));
        return PageResult.from(page, item -> ItemResponse.from(item, names.get(item.getCategoryId())));
    }

    private String categoryName(Long categoryId) {
        return categoryRepository.findById(categoryId).map(ServiceCategory::getName).orElse(null);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
