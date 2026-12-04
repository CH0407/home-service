package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.RankingConfigUpdateRequest;
import com.homeservice.dto.request.RankingWeightsRequest;
import com.homeservice.dto.response.RankingConfigResponse;
import com.homeservice.entity.RankingConfig;
import com.homeservice.repository.RankingConfigRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 服务人员排名参数配置：管理端查询与更新。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RankingConfigService {

    /** 五维度权重键，顺序与前端展示一致。 */
    public static final List<String> WEIGHT_KEYS = List.of(
            "weight_rating",
            "weight_volume",
            "weight_qualification",
            "weight_cancellation",
            "weight_report");

    /** 权重合计的浮点误差容忍度。 */
    private static final double WEIGHT_SUM_TOLERANCE = 1e-6;

    private final RankingConfigRepository configRepository;
    private final StaffScoreService staffScoreService;
    private final AuditLogService auditLogService;

    public List<RankingConfigResponse> list() {
        return configRepository.findAllByOrderByConfigKeyAsc().stream()
                .map(RankingConfigResponse::from)
                .toList();
    }

    /** 更新已有配置项；只接受数字，避免写入无法参与计算的配置值。 */
    @Transactional
    public RankingConfigResponse update(String key, RankingConfigUpdateRequest request, AuthUser operator) {
        RankingConfig config = configRepository.findById(key)
                .orElseThrow(() -> new BizException(40400, "配置项不存在", HttpStatus.NOT_FOUND));

        String value = request.configValue().trim();
        try {
            new BigDecimal(value);
        } catch (NumberFormatException ex) {
            throw new BizException(10001, "配置值必须是数字");
        }

        config.setConfigValue(value);
        config.setUpdatedBy(operator.id());
        configRepository.save(config);

        auditLogService.record(operator, "CONFIG", "UPDATE", "RANKING_CONFIG", null,
                key + "=" + value);
        return RankingConfigResponse.from(config);
    }

    /**
     * 一次性更新五维度权重：合计必须等于 1（容忍 1e-6），写审计日志并触发全量重算。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<RankingConfigResponse> updateWeights(RankingWeightsRequest request, AuthUser operator) {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        weights.put("weight_rating", request.weightRating());
        weights.put("weight_volume", request.weightVolume());
        weights.put("weight_qualification", request.weightQualification());
        weights.put("weight_cancellation", request.weightCancellation());
        weights.put("weight_report", request.weightReport());

        BigDecimal sum = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (Math.abs(sum.doubleValue() - 1.0) > WEIGHT_SUM_TOLERANCE) {
            throw new BizException(10001, "五个维度权重之和必须等于 1");
        }

        StringBuilder note = new StringBuilder("五维度权重：");
        boolean first = true;
        for (Map.Entry<String, BigDecimal> entry : weights.entrySet()) {
            if (!first) {
                note.append("，");
            }
            first = false;
            String value = entry.getValue().stripTrailingZeros().toPlainString();
            note.append(entry.getKey()).append('=').append(value);
            saveWeight(entry.getKey(), entry.getValue(), operator.id());
        }

        auditLogService.record(operator, "CONFIG", "UPDATE", "RANKING_CONFIG", null, note.toString());
        staffScoreService.recalculateAll("排名权重调整");
        return list();
    }

    private void saveWeight(String key, BigDecimal value, Long operatorId) {
        RankingConfig config = configRepository.findById(key).orElseGet(() -> {
            RankingConfig created = new RankingConfig();
            created.setConfigKey(key);
            return created;
        });
        config.setConfigValue(value.stripTrailingZeros().toPlainString());
        config.setUpdatedBy(operatorId);
        configRepository.save(config);
    }
}
