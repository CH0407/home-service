package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.PricingType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicePricingServiceTest {

    private final ServicePricingService service = new ServicePricingService();

    @Test
    @DisplayName("固定套餐：份数同时影响金额和服务时长")
    void fixedUsesQuantityForPriceAndDuration() {
        ServiceItem item = item(PricingType.FIXED, 10000, 60, 1, 5);

        var result = service.calculate(item, 2);

        assertThat(result.totalAmountFen()).isEqualTo(20000);
        assertThat(result.durationMinutes()).isEqualTo(120);
    }

    @Test
    @DisplayName("按小时：购买小时数直接决定服务时长")
    void hourlyUsesPurchasedHours() {
        ServiceItem item = item(PricingType.HOURLY, 8000, null, 1, 12);

        var result = service.calculate(item, 3);

        assertThat(result.totalAmountFen()).isEqualTo(24000);
        assertThat(result.durationMinutes()).isEqualTo(180);
    }

    @Test
    @DisplayName("按面积：价格乘面积，时长按每小时产能向上取整")
    void areaDerivesDurationFromCapacity() {
        ServiceItem item = item(PricingType.AREA, 800, 30, 1, 1000);
        item.setAreaPerHour(50);

        var result = service.calculate(item, 100);

        assertThat(result.totalAmountFen()).isEqualTo(80000);
        assertThat(result.durationMinutes()).isEqualTo(150);
    }

    @Test
    @DisplayName("按件：首件时长 + 追加件时长")
    void pieceUsesIncrementalDuration() {
        ServiceItem item = item(PricingType.PIECE, 12000, 40, 1, 20);
        item.setExtraDurationMinutes(20);

        var result = service.calculate(item, 3);

        assertThat(result.totalAmountFen()).isEqualTo(36000);
        assertThat(result.durationMinutes()).isEqualTo(80);
    }

    @Test
    @DisplayName("询价项目不能绕过报价直接下单")
    void quoteCannotBeOrderedDirectly() {
        ServiceItem item = item(PricingType.QUOTE, 10000, null, 1, 1);

        assertThatThrownBy(() -> service.calculate(item, 1))
                .isInstanceOf(BizException.class)
                .extracting(error -> ((BizException) error).getCode())
                .isEqualTo(80002);
    }

    private ServiceItem item(PricingType type, int price, Integer duration, int min, int max) {
        ServiceItem item = new ServiceItem();
        item.setPricingType(type);
        item.setPriceFen(price);
        item.setDurationMinutes(duration);
        item.setMinQuantity(min);
        item.setMaxQuantity(max);
        return item;
    }
}
