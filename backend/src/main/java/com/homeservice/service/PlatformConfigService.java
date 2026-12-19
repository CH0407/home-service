package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.PlatformConfigUpdateRequest;
import com.homeservice.dto.response.PlatformConfigResponse;
import com.homeservice.entity.PlatformConfig;
import com.homeservice.repository.PlatformConfigRepository;
import com.homeservice.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 平台参数中心：抽成比例、结算周期、可约时段粒度、订单超时等。
 *
 * <p>参数以字符串落库，按 {@code value_type} 在读取时解析；解析失败一律回退默认值，
 * 保证单个参数异常不会让下单、结算等主链路不可用。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlatformConfigService {

    /** 接单模式：按时段选人。 */
    public static final String BOOKING_MODE = "booking.mode";
    /** 可约时段粒度（分钟）。 */
    public static final String SLOT_MINUTES = "booking.slot_minutes";
    /** 客户可提前预约天数。 */
    public static final String ADVANCE_DAYS = "booking.advance_days";
    /** 待确认订单自动取消时长（小时）。 */
    public static final String CONFIRM_TIMEOUT_HOURS = "order.confirm_timeout_hours";
    /** 取消免费窗（小时）：距服务开始不少于该时长取消不收费。 */
    public static final String CANCEL_FREE_HOURS = "order.cancel_free_hours";
    /** 取消费比例：免费窗内取消按实付金额的比例收取违约金。 */
    public static final String CANCEL_FEE_RATE = "order.cancel_fee_rate";
    /** 单笔取消费上限（分）。 */
    public static final String CANCEL_FEE_CAP_FEN = "order.cancel_fee_cap_fen";
    /** 下单最晚提前量（分钟）。 */
    public static final String MIN_LEAD_MINUTES = "booking.min_lead_minutes";
    /** 自助改约截止（分钟）。 */
    public static final String RESCHEDULE_MIN_MINUTES = "booking.reschedule_min_minutes";
    /** 单客户在途订单上限。 */
    public static final String MAX_ACTIVE_PER_USER = "order.max_active_per_user";
    /** 平台抽成比例。 */
    public static final String COMMISSION_RATE = "settlement.commission_rate";
    /** 服务完成后的售后与收入冻结天数。 */
    public static final String SETTLEMENT_HOLD_DAYS = "settlement.hold_days";
    public static final String PAYMENT_TIMEOUT_MINUTES = "payment.pay_timeout_minutes";
    public static final String WORKER_OFFER_TIMEOUT_MINUTES = "order.worker_offer_timeout_minutes";

    private static final String MODE_PICK_SLOT = "PICK_SLOT";

    private final PlatformConfigRepository configRepository;
    private final AuditLogService auditLogService;

    public List<PlatformConfigResponse> list() {
        return configRepository.findAllByOrderByConfigKeyAsc().stream()
                .map(PlatformConfigResponse::from)
                .toList();
    }

    /** 修改参数：按 value_type 校验后落库，并写审计日志。 */
    @Transactional(rollbackFor = Exception.class)
    public PlatformConfigResponse update(String key, PlatformConfigUpdateRequest request, AuthUser operator) {
        PlatformConfig config = configRepository.findById(key)
                .orElseThrow(() -> new BizException(40400, "配置项不存在", HttpStatus.NOT_FOUND));
        String value = request.configValue().trim();
        validateValue(key, config.getValueType(), value);
        config.setConfigValue(value);
        config.setUpdatedBy(operator.id());
        configRepository.save(config);
        auditLogService.record(operator, "CONFIG", "UPDATE", "PLATFORM_CONFIG", null, key + "=" + value);
        return PlatformConfigResponse.from(config);
    }

    /** 当前是否为「按时段选人」模式。 */
    public boolean isPickSlotMode() {
        return MODE_PICK_SLOT.equalsIgnoreCase(stringValue(BOOKING_MODE, MODE_PICK_SLOT));
    }

    public int slotMinutes() {
        int value = intValue(SLOT_MINUTES, 30);
        return value <= 0 ? 30 : value;
    }

    public int advanceDays() {
        int value = intValue(ADVANCE_DAYS, 14);
        return value <= 0 ? 14 : value;
    }

    public int confirmTimeoutHours() {
        int value = intValue(CONFIRM_TIMEOUT_HOURS, 48);
        return value <= 0 ? 48 : value;
    }

    /** 取消免费窗小时数，默认 24 小时。 */
    public int cancelFreeHours() {
        int value = intValue(CANCEL_FREE_HOURS, 24);
        return value < 0 ? 24 : value;
    }

    /** 取消费比例，默认 10%，取值越界回退默认值。 */
    public BigDecimal cancelFeeRate() {
        BigDecimal value = decimalValue(CANCEL_FEE_RATE, new BigDecimal("0.10"));
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            return new BigDecimal("0.10");
        }
        return value;
    }

    /** 单笔取消费上限（分），默认 5000 分（50 元）。 */
    public int cancelFeeCapFen() {
        long value = longValue(CANCEL_FEE_CAP_FEN, 5000L);
        if (value < 0) {
            return 5000;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    /** 下单最晚提前量（分钟），默认 120 分钟。 */
    public int minLeadMinutes() {
        int value = intValue(MIN_LEAD_MINUTES, 120);
        return value < 0 ? 120 : value;
    }

    /** 自助改约截止（分钟），默认 240 分钟。 */
    public int rescheduleMinMinutes() {
        int value = intValue(RESCHEDULE_MIN_MINUTES, 240);
        return value < 0 ? 240 : value;
    }

    public int maxActiveOrdersPerUser() {
        int value = intValue(MAX_ACTIVE_PER_USER, 10);
        return value <= 0 ? 10 : value;
    }

    /** 平台抽成比例，默认 5%。 */
    public BigDecimal commissionRate() {
        BigDecimal value = decimalValue(COMMISSION_RATE, new BigDecimal("0.05"));
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            return new BigDecimal("0.05");
        }
        return value;
    }

    /** 服务完成后的冻结天数，默认 7 天。 */
    public int settlementHoldDays() {
        int value = intValue(SETTLEMENT_HOLD_DAYS, 7);
        return value < 0 ? 7 : value;
    }

    public int paymentTimeoutMinutes() {
        int value = intValue(PAYMENT_TIMEOUT_MINUTES, 30);
        return value <= 0 ? 30 : value;
    }

    public int workerOfferTimeoutMinutes() {
        int value = intValue(WORKER_OFFER_TIMEOUT_MINUTES, 30);
        return value <= 0 ? 30 : value;
    }

    public String stringValue(String key, String defaultValue) {
        return configRepository.findById(key)
                .map(PlatformConfig::getConfigValue)
                .filter(value -> !value.isBlank())
                .orElse(defaultValue);
    }

    public int intValue(String key, int defaultValue) {
        try {
            return Integer.parseInt(stringValue(key, String.valueOf(defaultValue)).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public long longValue(String key, long defaultValue) {
        try {
            return Long.parseLong(stringValue(key, String.valueOf(defaultValue)).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public BigDecimal decimalValue(String key, BigDecimal defaultValue) {
        try {
            return new BigDecimal(stringValue(key, defaultValue.toPlainString()).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private void validateValue(String key, String valueType, String value) {
        switch (valueType) {
            case "INT" -> {
                try {
                    int parsed = Integer.parseInt(value);
                    if (parsed < 0) {
                        throw new BizException(10001, "配置值不能为负数");
                    }
                } catch (NumberFormatException ex) {
                    throw new BizException(10001, "配置值必须是整数");
                }
            }
            case "DECIMAL" -> {
                try {
                    BigDecimal parsed = new BigDecimal(value);
                    if (parsed.compareTo(BigDecimal.ZERO) < 0 || parsed.compareTo(BigDecimal.ONE) > 0) {
                        throw new BizException(10001, "比例类配置必须在 0 到 1 之间");
                    }
                } catch (NumberFormatException ex) {
                    throw new BizException(10001, "配置值必须是数字");
                }
            }
            case "BOOLEAN" -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new BizException(10001, "配置值必须是 true 或 false");
                }
            }
            default -> {
                // STRING：由业务自行解释（如 PICK_SLOT、T+1、02:00）
            }
        }
    }
}
