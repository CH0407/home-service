package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.ServiceItemRequest;
import com.homeservice.dto.response.CategoryResponse;
import com.homeservice.dto.response.ItemPublicResponse;
import com.homeservice.dto.response.ItemResponse;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.service.ItemStatusMachine.ItemAction;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 服务分类与项目。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderRepository orderRepository;
    private final ItemStatusMachine statusMachine;

    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAllByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    public PageResult<ItemPublicResponse> listPublicItems(String category, Long categoryId, String keyword,
                                                          Integer page, Integer pageSize) {
        // 默认按「最新发布」排序：ID 自增，倒序即最近创建/发布的项目在前。
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<ServiceItem> items = itemRepository.search(ServiceItemStatus.ON_SALE,
                resolveCategoryId(category, categoryId), blankToNull(keyword), pageable);
        Map<Long, String> names = categoryNames();
        return PageResult.from(items, item -> ItemPublicResponse.from(item, names.get(item.getCategoryId())));
    }

    public ItemPublicResponse getPublicItem(Long id) {
        ServiceItem item = findItem(id);
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND);
        }
        return ItemPublicResponse.from(item, categoryName(item.getCategoryId()));
    }

    public ItemResponse getAdminItem(Long id) {
        ServiceItem item = findItem(id);
        return ItemResponse.from(item, categoryName(item.getCategoryId()));
    }

    public PageResult<ItemResponse> listAdminItems(ServiceItemStatus status, String category, Long categoryId,
                                                   String keyword, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.ASC, "id"));
        Page<ServiceItem> items = itemRepository.search(status, resolveCategoryId(category, categoryId),
                blankToNull(keyword), pageable);
        return toPageResult(items);
    }

    @Transactional
    public ItemResponse createItem(ServiceItemRequest request) {
        ServiceCategory category = requireCategory(request.categoryId());
        if (itemRepository.existsByCategoryIdAndName(request.categoryId(), request.name().trim())) {
            throw new BizException(60004, "同分类下项目名称重复", HttpStatus.CONFLICT);
        }

        ServiceItem item = new ServiceItem();
        applyItemRequest(item, request);
        item.setStatus(ServiceItemStatus.ON_SALE);
        item.setSalesCount(0);
        return ItemResponse.from(itemRepository.save(item), category.getName());
    }

    @Transactional
    public ItemResponse updateItem(Long id, ServiceItemRequest request) {
        ServiceItem item = findItem(id);
        ServiceCategory category = requireCategory(request.categoryId());
        if (itemRepository.existsByCategoryIdAndNameAndIdNot(request.categoryId(), request.name().trim(), id)) {
            throw new BizException(60004, "同分类下项目名称重复", HttpStatus.CONFLICT);
        }
        applyItemRequest(item, request);
        return ItemResponse.from(itemRepository.save(item), category.getName());
    }

    @Transactional
    public ItemResponse updateStatus(Long id, String status) {
        ServiceItem item = findItem(id);
        ServiceItemStatus target = parseStatus(status);
        if (target != ServiceItemStatus.ON_SALE && target != ServiceItemStatus.OFF_SHELF) {
            throw new BizException(10001, "上下架状态仅支持 ON_SALE 或 OFF_SHELF");
        }
        if (target == item.getStatus()) {
            return ItemResponse.from(item, categoryName(item.getCategoryId()));
        }
        ItemAction action = target == ServiceItemStatus.ON_SALE ? ItemAction.RELIST : ItemAction.OFFLINE;
        item.setStatus(statusMachine.transit(item.getStatus(), action));
        ServiceItem saved = itemRepository.save(item);
        return ItemResponse.from(saved, categoryName(saved.getCategoryId()));
    }

    @Transactional
    public void deleteItem(Long id) {
        ServiceItem item = findItem(id);
        if (orderRepository.existsByItemId(id)) {
            throw new BizException(60005, "项目存在关联订单，不可删除", HttpStatus.CONFLICT);
        }
        itemRepository.delete(item);
    }

    private void applyItemRequest(ServiceItem item, ServiceItemRequest request) {
        item.setCategoryId(request.categoryId());
        item.setName(request.name().trim());
        item.setSummary(request.summary());
        item.setPriceFen(request.priceFen());
        item.setUnit(request.unit().trim());
        item.setDurationMinutes(request.durationMinutes());
        item.setDescription(request.description());
        item.setCoverUrl(request.coverUrl());
    }

    private ServiceItem findItem(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
    }

    private ServiceCategory requireCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BizException(60001, "服务分类不存在", HttpStatus.NOT_FOUND));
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

    private ServiceItemStatus parseStatus(String status) {
        try {
            return ServiceItemStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BizException(10001, "状态取值不合法");
        }
    }

    private PageResult<ItemResponse> toPageResult(Page<ServiceItem> page) {
        Map<Long, String> names = categoryNames();
        return PageResult.from(page, item -> ItemResponse.from(item, names.get(item.getCategoryId())));
    }

    private String categoryName(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .map(ServiceCategory::getName)
                .orElse(null);
    }

    private Map<Long, String> categoryNames() {
        return categoryRepository.findAll().stream()
                .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName,
                        (left, right) -> left));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
