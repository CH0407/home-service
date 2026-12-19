package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.PricingType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 标准服务项目的价格与排期时长统一计算。 */
@Component
public class ServicePricingService {

    public PricingResult calculate(ServiceItem item, int quantity) {
        PricingType type = item.getPricingType() == null ? PricingType.FIXED : item.getPricingType();
        if (type == PricingType.QUOTE) {
            throw new BizException(80002, "该项目为询价服务，请先提交需求并确认报价", HttpStatus.CONFLICT);
        }
        int min = item.getMinQuantity() == null ? 1 : item.getMinQuantity();
        int max = item.getMaxQuantity() == null ? defaultMax(type) : item.getMaxQuantity();
        if (quantity < min || quantity > max) {
            throw new BizException(10001, "数量需在 " + min + " 到 " + max + " 之间");
        }
        long total = Math.multiplyExact((long) item.getPriceFen(), quantity);
        int duration = switch (type) {
            case FIXED -> base(item, 60) * quantity;
            case HOURLY -> Math.multiplyExact(quantity, 60);
            case AREA -> areaDuration(item, quantity);
            case PIECE -> base(item, 30) + Math.max(0, quantity - 1)
                    * Math.max(0, item.getExtraDurationMinutes() == null ? 0 : item.getExtraDurationMinutes());
            case QUOTE -> throw new BizException(80002, "该项目为询价服务");
        };
        if (total > Integer.MAX_VALUE || duration <= 0) {
            throw new BizException(10001, "数量或服务时长超出范围");
        }
        return new PricingResult((int) total, duration);
    }

    private int areaDuration(ServiceItem item, int area) {
        int perHour = item.getAreaPerHour() == null || item.getAreaPerHour() <= 0
                ? 50 : item.getAreaPerHour();
        long rawMinutes = (long) area * 60 / perHour;
        int rounded = (int) (((rawMinutes + 29) / 30) * 30);
        return base(item, 0) + Math.max(30, rounded);
    }

    private int base(ServiceItem item, int fallback) {
        return item.getDurationMinutes() == null || item.getDurationMinutes() <= 0
                ? fallback : item.getDurationMinutes();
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

    public record PricingResult(int totalAmountFen, int durationMinutes) {
    }
}
