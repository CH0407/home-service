package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.ServiceItemRequest;
import com.homeservice.dto.response.CategoryResponse;
import com.homeservice.dto.response.ItemPublicResponse;
import com.homeservice.dto.response.ItemResponse;
import com.homeservice.entity.RankingConfig;
import com.homeservice.entity.ServiceCategory;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.PricingType;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.RankingConfigRepository;
import com.homeservice.repository.ServiceCategoryRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.service.ItemStatusMachine.ItemAction;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 服务分类与项目。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

    /** 综合排序：服务人员分数权重。 */
    private static final String SORT_COMPREHENSIVE = "comprehensive";
    /** 最新发布。 */
    private static final String SORT_LATEST = "latest";
    /** 价格从低到高。 */
    private static final String SORT_PRICE_ASC = "price_asc";
    /** 新鲜度衰减窗口：7 天。 */
    private static final double FRESHNESS_WINDOW_DAYS = 7;

    private final ServiceCategoryRepository categoryRepository;
    private final ServiceItemRepository itemRepository;
    private final ServiceOrderRepository orderRepository;
    private final StaffRepository staffRepository;
    private final StaffScoreRepository staffScoreRepository;
    private final RankingConfigRepository rankingConfigRepository;
    private final ItemStatusMachine statusMachine;

    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAllByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    public PageResult<ItemPublicResponse> listPublicItems(String category, Long categoryId, String keyword,
                                                          String sort, Integer page, Integer pageSize) {
        // 先校验分页参数，再在内存中完成综合排序与分页。
        Pageable pageable = PageSupport.of(page, pageSize, Sort.unsorted());
        List<ServiceItem> items = itemRepository.searchList(ServiceItemStatus.ON_SALE,
                resolveCategoryId(category, categoryId), blankToNull(keyword));

        ItemRankContext rankContext = loadRankContext(items);
        Map<Long, String> names = categoryNames();
        List<ServiceItem> sorted = sortItems(items, normalizeSort(sort), rankContext);

        int from = Math.min(pageable.getPageNumber() * pageable.getPageSize(), sorted.size());
        int to = Math.min(from + pageable.getPageSize(), sorted.size());
        List<ItemPublicResponse> records = sorted.subList(from, to).stream()
                .map(item -> ItemPublicResponse.from(item, names.get(item.getCategoryId()),
                        rankContext.levelOf(item.getOwnerStaffId())))
                .toList();
        return new PageResult<>(records, sorted.size(), pageable.getPageNumber() + 1, pageable.getPageSize());
    }

    public ItemPublicResponse getPublicItem(Long id) {
        ServiceItem item = findItem(id);
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND);
        }
        ItemRankContext rankContext = loadRankContext(List.of(item));
        return ItemPublicResponse.from(item, categoryName(item.getCategoryId()),
                rankContext.levelOf(item.getOwnerStaffId()));
    }

    /** 综合排序：0.6 × 人员分数/100 + 0.4 × 新鲜度；权重来自 ranking_config。 */
    private List<ServiceItem> sortItems(List<ServiceItem> items, String sort, ItemRankContext rankContext) {
        List<ServiceItem> sorted = new ArrayList<>(items);
        if (SORT_LATEST.equals(sort)) {
            sorted.sort(Comparator
                    .comparing(ServiceItem::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(ServiceItem::getId, Comparator.reverseOrder()));
            return sorted;
        }
        if (SORT_PRICE_ASC.equals(sort)) {
            sorted.sort(Comparator
                    .comparing(ServiceItem::getPriceFen, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ServiceItem::getId, Comparator.reverseOrder()));
            return sorted;
        }

        double[] weights = itemRankWeights();
        LocalDateTime now = LocalDateTime.now();
        Map<Long, Double> ranks = new HashMap<>();
        for (ServiceItem item : sorted) {
            double staffScore = rankContext.scoreOf(item.getOwnerStaffId());
            ranks.put(item.getId(), weights[0] * staffScore / 100
                    + weights[1] * freshness(item.getCreatedAt(), now));
        }
        sorted.sort(Comparator
                .comparingDouble((ServiceItem item) -> ranks.getOrDefault(item.getId(), 0.0)).reversed()
                .thenComparing(ServiceItem::getId, Comparator.reverseOrder()));
        return sorted;
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return SORT_COMPREHENSIVE;
        }
        String normalized = sort.trim().toLowerCase();
        if (SORT_COMPREHENSIVE.equals(normalized) || SORT_LATEST.equals(normalized)
                || SORT_PRICE_ASC.equals(normalized)) {
            return normalized;
        }
        throw new BizException(10001, "sort 仅支持 comprehensive、latest、price_asc");
    }

    /** 新鲜度 = 1 / (1 + 发布天数 / 7)。 */
    private double freshness(LocalDateTime createdAt, LocalDateTime now) {
        if (createdAt == null) {
            return 0;
        }
        long days = Math.max(0, Duration.between(createdAt, now).toDays());
        return 1.0 / (1.0 + days / FRESHNESS_WINDOW_DAYS);
    }

    /** 读取综合排序两个权重，缺失或非法时回退 0.6 / 0.4。 */
    private double[] itemRankWeights() {
        double staffWeight = 0.6;
        double freshnessWeight = 0.4;
        for (RankingConfig config : rankingConfigRepository.findAll()) {
            if ("item_rank_staff_weight".equals(config.getConfigKey())) {
                staffWeight = parseDouble(config.getConfigValue(), staffWeight);
            } else if ("item_rank_freshness_weight".equals(config.getConfigKey())) {
                freshnessWeight = parseDouble(config.getConfigValue(), freshnessWeight);
            }
        }
        return new double[]{staffWeight, freshnessWeight};
    }

    private double parseDouble(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException | NullPointerException ex) {
            return fallback;
        }
    }

    /** 批量加载项目归属人员的分数与等级，避免逐条查询。 */
    private ItemRankContext loadRankContext(List<ServiceItem> items) {
        List<Long> staffIds = items.stream()
                .map(ServiceItem::getOwnerStaffId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (staffIds.isEmpty()) {
            return ItemRankContext.EMPTY;
        }
        Map<Long, Long> staffUserIds = staffRepository.findAllById(staffIds).stream()
                .collect(Collectors.toMap(Staff::getId, Staff::getUserId));
        if (staffUserIds.isEmpty()) {
            return ItemRankContext.EMPTY;
        }
        List<Long> userIds = staffUserIds.values().stream().filter(Objects::nonNull).distinct().toList();
        Map<Long, StaffScore> scores = staffScoreRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(StaffScore::getUserId, score -> score));
        return new ItemRankContext(staffUserIds, scores);
    }

    /** 项目归属人员的分数上下文；冻结或无记录时按 0 分、无等级处理。 */
    private record ItemRankContext(Map<Long, Long> staffUserIds, Map<Long, StaffScore> scores) {

        static final ItemRankContext EMPTY = new ItemRankContext(Map.of(), Map.of());

        StaffScore scoreRecordOf(Long staffId) {
            if (staffId == null) {
                return null;
            }
            Long userId = staffUserIds.get(staffId);
            if (userId == null) {
                return null;
            }
            StaffScore score = scores.get(userId);
            if (score == null || Boolean.TRUE.equals(score.getFrozen())) {
                return null;
            }
            return score;
        }

        double scoreOf(Long staffId) {
            StaffScore score = scoreRecordOf(staffId);
            return score == null || score.getScore() == null ? 0 : score.getScore().doubleValue();
        }

        ScoreLevel levelOf(Long staffId) {
            StaffScore score = scoreRecordOf(staffId);
            return score == null ? null : score.getLevel();
        }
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
