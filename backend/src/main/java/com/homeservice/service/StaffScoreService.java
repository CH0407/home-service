package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.StaffScoreUpdateRequest;
import com.homeservice.dto.response.MyScoreResponse;
import com.homeservice.dto.response.ScoreHistoryResponse;
import com.homeservice.dto.response.StaffScoreResponse;
import com.homeservice.entity.ScoreHistory;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.ScoreLevel;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.RankingConfigRepository;
import com.homeservice.repository.ScoreHistoryRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import tools.jackson.core.type.TypeReference;

/** 服务人员排名得分：自查、管理端查询与手工调整、自动重算，变更写入历史。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffScoreService {

    private final StaffScoreRepository scoreRepository;
    private final ScoreHistoryRepository historyRepository;
    private final StaffRepository staffRepository;
    private final RankingConfigRepository configRepository;
    private final StaffStatsService statsService;
    private final AuditLogService auditLogService;
    private final tools.jackson.databind.json.JsonMapper jsonMapper;

    /** 服务人员查看自己的得分；尚未生成时返回 0 分/待提升。 */
    public StaffScoreResponse getMine(AuthUser operator) {
        Staff staff = requireStaff(operator);
        return scoreRepository.findByUserId(operator.id())
                .map(score -> StaffScoreResponse.of(score, staff))
                .orElseGet(() -> StaffScoreResponse.empty(operator.id(), staff));
    }

    /**
     * 服务人员查看信用详情：总分、等级、五维度得分与一条「最该改进」建议。
     * 五维度取自 detail_json：服务评分、成交活跃、资质认证、取消扣减、举报扣减。
     */
    public MyScoreResponse myScore(AuthUser operator) {
        requireStaff(operator);
        StaffScore score = scoreRepository.findByUserId(operator.id()).orElse(null);
        StaffScoreCalculator.RankingConfig config = loadCalculatorConfig();
        Map<String, Object> detail = parseDetail(score == null ? null : score.getDetailJson());

        double rating = numberValue(detail, "ratingScore");
        double volume = numberValue(detail, "volumeScore");
        double qualification = numberValue(detail, "qualificationScore");
        double cancellation = numberValue(detail, "cancellationScore");
        double report = numberValue(detail, "reportScore");

        List<MyScoreResponse.ScoreDimension> dimensions = List.of(
                dimension("rating", "服务评分", rating, 100 * config.weightRating()),
                dimension("volume", "成交活跃", volume, 100 * config.weightVolume()),
                dimension("qualification", "资质认证", qualification, 100 * config.weightQualification()),
                dimension("cancellation", "取消控制", cancellation, 100 * config.weightCancellation()),
                dimension("report", "举报控制", report, 100 * config.weightReport()));

        BigDecimal total = score == null ? BigDecimal.ZERO : score.getScore();
        ScoreLevel level = score == null ? ScoreLevel.IMPROVING : score.getLevel();
        String suggestion = score == null
                ? "暂无评分数据，完成订单并获得评价后会自动生成评分。"
                : suggest(dimensions);
        return new MyScoreResponse(total, level, level.label(), dimensions, suggestion);
    }

    private MyScoreResponse.ScoreDimension dimension(String key, String label, double value, double max) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        int percent = (int) Math.round(Math.min(100, Math.max(0, max <= 0 ? 0 : value / max * 100)));
        return new MyScoreResponse.ScoreDimension(key, label, rounded, percent, false);
    }

    /** 取五个维度中百分比最低的一项作为「最该改进」。 */
    private String suggest(List<MyScoreResponse.ScoreDimension> dimensions) {
        MyScoreResponse.ScoreDimension weakest = dimensions.stream()
                .min(Comparator.comparingInt(MyScoreResponse.ScoreDimension::percent))
                .orElse(null);
        if (weakest == null || weakest.percent() >= 85) {
            return "各项表现稳定，继续保持并及时响应订单。";
        }
        return switch (weakest.key()) {
            case "rating" -> "服务评分最该提升：关注准时率与服务态度，争取更多好评。";
            case "volume" -> "成交活跃度最该提升：完善项目描述、保持及时响应，提升接单量。";
            case "qualification" -> "资质认证最该提升：完成从业资质核验可提升排名权重。";
            case "cancellation" -> "取消控制最该提升：合理规划接单时段，减少确认后取消。";
            case "report" -> "举报控制最该提升：规范服务流程，并对有争议的评价及时申诉。";
            default -> "保持当前服务质量即可。";
        };
    }

    private Map<String, Object> parseDetail(String json) {
        if (json == null || json.isBlank() || "null".equals(json.trim())) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException ex) {
            return Map.of();
        }
    }

    private double numberValue(Map<String, Object> detail, String key) {
        if (detail == null) {
            return 0;
        }
        Object value = detail.get(key);
        return value instanceof Number number ? number.doubleValue() : 0;
    }

    /** 服务人员查看自己的得分变更历史。 */
    public PageResult<ScoreHistoryResponse> historyMine(AuthUser operator, Integer page, Integer pageSize) {
        requireStaff(operator);
        return history(operator.id(), page, pageSize);
    }

    /** 管理端分页查询得分。 */
    public PageResult<StaffScoreResponse> list(ScoreLevel level, Boolean frozen, String keyword,
                                               Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<StaffScore> scores = scoreRepository.search(level, frozen, blankToNull(keyword), pageable);
        Map<Long, Staff> staffMap = loadStaff(scores.getContent());
        return PageResult.from(scores, score -> StaffScoreResponse.of(score, staffMap.get(score.getUserId())));
    }

    public StaffScoreResponse get(Long userId) {
        Staff staff = findStaff(userId);
        StaffScore score = scoreRepository.findByUserId(userId)
                .orElseThrow(() -> new BizException(40400, "排名得分不存在", HttpStatus.NOT_FOUND));
        return StaffScoreResponse.of(score, staff);
    }

    public PageResult<ScoreHistoryResponse> history(Long userId, Integer page, Integer pageSize) {
        findStaff(userId);
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResult.from(historyRepository.findByUserId(userId, pageable), ScoreHistoryResponse::from);
    }

    /** 管理端手工调整得分；首次生成或分数变化时写入 score_history。 */
    @Transactional
    public StaffScoreResponse update(Long userId, StaffScoreUpdateRequest request, AuthUser operator) {
        Staff staff = findStaff(userId);
        Optional<StaffScore> existing = scoreRepository.findByUserId(userId);
        StaffScore score = existing.orElseGet(() -> {
            StaffScore created = new StaffScore();
            created.setUserId(userId);
            return created;
        });

        BigDecimal oldScore = existing.map(StaffScore::getScore).orElse(null);
        BigDecimal newScore = request.score().setScale(2, RoundingMode.HALF_UP);
        score.setScore(newScore);
        score.setLevel(computeLevel(newScore));
        if (request.detailJson() != null && !request.detailJson().isNull()) {
            score.setDetailJson(request.detailJson().toString());
        } else if (score.getDetailJson() == null || score.getDetailJson().isBlank()
                || "null".equals(score.getDetailJson().trim())) {
            // 避免 JSON null 落库导致信用详情读取失败，空明细统一存为空对象
            score.setDetailJson("{}");
        }
        // 手工调分默认冻结，避免次日自动重算覆盖人工调整结果；如确需恢复自动重算可显式传 frozen=false
        score.setFrozen(request.frozen() == null ? Boolean.TRUE : request.frozen());
        scoreRepository.save(score);

        if (oldScore == null || oldScore.compareTo(newScore) != 0) {
            ScoreHistory history = new ScoreHistory();
            history.setUserId(userId);
            history.setOldScore(oldScore);
            history.setNewScore(newScore);
            history.setReason(request.reason().trim());
            historyRepository.save(history);
        }

        auditLogService.record(operator, "STAFF", "UPDATE", "STAFF_SCORE", userId,
                "得分 " + (oldScore == null ? "无" : oldScore) + " -> " + newScore + "，原因：" + request.reason().trim());
        return StaffScoreResponse.of(score, staff);
    }

    /**
     * 自动重算：读取 ranking_config、汇总统计、调用纯函数计算器并落库。
     * 分数发生变化时写入 score_history；frozen = true 直接跳过。
     *
     * @param userId 服务人员账号 ID（sys_user.id）
     * @param reason 变更原因，写入 score_history.reason
     */
    @Transactional(rollbackFor = Exception.class)
    public StaffScoreResponse recalculate(Long userId, String reason) {
        Staff staff = findStaff(userId);
        Optional<StaffScore> existing = scoreRepository.findByUserId(userId);
        if (existing.map(StaffScore::getFrozen).orElse(false)) {
            // 冻结人员不参与自动重算，保留原分数与等级。
            return existing.map(score -> StaffScoreResponse.of(score, staff))
                    .orElseGet(() -> StaffScoreResponse.empty(userId, staff));
        }

        StaffScoreCalculator.RankingConfig config = loadCalculatorConfig();
        StaffScoreCalculator.StaffStats stats = statsService.collect(userId);
        StaffScoreCalculator.ScoreResult result = StaffScoreCalculator.calcScore(stats, config);

        StaffScore score = existing.orElseGet(() -> {
            StaffScore created = new StaffScore();
            created.setUserId(userId);
            return created;
        });
        BigDecimal oldScore = existing.map(StaffScore::getScore).orElse(null);
        score.setScore(result.score());
        score.setLevel(result.level());
        score.setDetailJson(jsonMapper.writeValueAsString(result.detail()));
        scoreRepository.save(score);

        if (oldScore == null || oldScore.compareTo(result.score()) != 0) {
            ScoreHistory history = new ScoreHistory();
            history.setUserId(userId);
            history.setOldScore(oldScore);
            history.setNewScore(result.score());
            history.setReason(reason == null || reason.isBlank() ? "自动重算" : reason.trim());
            historyRepository.save(history);
        }
        return StaffScoreResponse.of(score, staff);
    }

    /**
     * 全量重算：用于排名权重调整后校正，跳过 frozen = true 的人员。
     *
     * @return 实际重算人数
     */
    @Transactional(rollbackFor = Exception.class)
    public int recalculateAll(String reason) {
        int count = 0;
        for (Staff staff : staffRepository.findAll()) {
            if (scoreRepository.findByUserId(staff.getUserId())
                    .map(StaffScore::getFrozen).orElse(false)) {
                continue;
            }
            recalculate(staff.getUserId(), reason);
            count++;
        }
        return count;
    }

    /** 从 ranking_config 组装计算参数；缺失项使用五维默认值。 */
    private StaffScoreCalculator.RankingConfig loadCalculatorConfig() {
        Map<String, String> values = new HashMap<>();
        for (com.homeservice.entity.RankingConfig config : configRepository.findAll()) {
            values.put(config.getConfigKey(), config.getConfigValue());
        }
        return new StaffScoreCalculator.RankingConfig(
                decimalValue(values, "weight_rating", 0.40),
                decimalValue(values, "weight_volume", 0.25),
                decimalValue(values, "weight_qualification", 0.10),
                decimalValue(values, "weight_cancellation", 0.15),
                decimalValue(values, "weight_report", 0.10),
                decimalValue(values, "rating_prior_mean", 3.5),
                intValue(values, "rating_prior_count", 5),
                intValue(values, "volume_cap", 30),
                decimalValue(values, "report_penalty", 5),
                intValue(values, "level_excellent_threshold", 85),
                intValue(values, "level_good_threshold", 70),
                intValue(values, "level_pass_threshold", 60));
    }

    private double decimalValue(Map<String, String> values, String key, double fallback) {
        String raw = values.get(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim()).doubleValue();
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private int intValue(Map<String, String> values, String key, int fallback) {
        String raw = values.get(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim()).intValue();
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private ScoreLevel computeLevel(BigDecimal score) {
        int value = score.intValue();
        if (value >= threshold("level_excellent_threshold", 85)) {
            return ScoreLevel.EXCELLENT;
        }
        if (value >= threshold("level_good_threshold", 70)) {
            return ScoreLevel.GOOD;
        }
        if (value >= threshold("level_pass_threshold", 60)) {
            return ScoreLevel.PASS;
        }
        return ScoreLevel.IMPROVING;
    }

    private int threshold(String key, int fallback) {
        return configRepository.findById(key)
                .map(config -> {
                    try {
                        return new BigDecimal(config.getConfigValue()).intValue();
                    } catch (NumberFormatException ex) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private Staff requireStaff(AuthUser operator) {
        if (operator.role() != UserRole.STAFF) {
            throw new BizException(1003, "没有访问权限", HttpStatus.FORBIDDEN);
        }
        return findStaff(operator.id());
    }

    private Staff findStaff(Long userId) {
        return staffRepository.findByUserId(userId)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    private Map<Long, Staff> loadStaff(Collection<StaffScore> scores) {
        List<Long> userIds = scores.stream().map(StaffScore::getUserId).distinct().toList();
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return staffRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(Staff::getUserId, staff -> staff));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
