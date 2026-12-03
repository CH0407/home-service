package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 状态机配置表：服务项目发布状态 + 服务人员履约联动。
 *
 * <p>所有涉及状态字段的变更都必须经由此类，非法流转统一抛 {@code code=2001}。</p>
 *
 * <p>服务项目：草稿 -(submit)-> 待审核 -(approve)-> 上架；待审核 -(reject)-> 已驳回；
 * 已驳回 -(submit)-> 待审核；上架 -(offline)-> 下架；下架 -(relist)-> 上架。</p>
 *
 * <p>服务人员联动：空闲 -(reserve)-> 已预订；已预订 -(release)-> 空闲；已预订 -(sold)-> 已成交；
 * 已成交 -(recycle)-> 空闲（结算回流）。</p>
 */
@Component
public class ItemStatusMachine {

    /** 服务项目发布动作。 */
    public enum ItemAction {
        SUBMIT, APPROVE, REJECT, OFFLINE, RELIST
    }

    /** 服务人员履约联动动作。 */
    public enum StaffAction {
        RESERVE, RELEASE, SOLD, RECYCLE
    }

    private record Transition<S, A>(S from, A action) {
    }

    private static final Map<Transition<ServiceItemStatus, ItemAction>, ServiceItemStatus> ITEM_TRANSITIONS = Map.of(
            new Transition<>(ServiceItemStatus.DRAFT, ItemAction.SUBMIT), ServiceItemStatus.PENDING_REVIEW,
            new Transition<>(ServiceItemStatus.REJECTED, ItemAction.SUBMIT), ServiceItemStatus.PENDING_REVIEW,
            new Transition<>(ServiceItemStatus.PENDING_REVIEW, ItemAction.APPROVE), ServiceItemStatus.ON_SALE,
            new Transition<>(ServiceItemStatus.PENDING_REVIEW, ItemAction.REJECT), ServiceItemStatus.REJECTED,
            new Transition<>(ServiceItemStatus.ON_SALE, ItemAction.OFFLINE), ServiceItemStatus.OFF_SHELF,
            new Transition<>(ServiceItemStatus.OFF_SHELF, ItemAction.RELIST), ServiceItemStatus.ON_SALE
    );

    private static final Map<Transition<StaffStatus, StaffAction>, StaffStatus> STAFF_LINK_TRANSITIONS = Map.of(
            new Transition<>(StaffStatus.IDLE, StaffAction.RESERVE), StaffStatus.BOOKED,
            new Transition<>(StaffStatus.BOOKED, StaffAction.RELEASE), StaffStatus.IDLE,
            new Transition<>(StaffStatus.BOOKED, StaffAction.SOLD), StaffStatus.SERVED,
            new Transition<>(StaffStatus.SERVED, StaffAction.RECYCLE), StaffStatus.IDLE
    );

    /** 计算服务项目的下一状态；非法流转抛 2001。 */
    public ServiceItemStatus transit(ServiceItemStatus current, ItemAction action) {
        ServiceItemStatus target = ITEM_TRANSITIONS.get(new Transition<>(current, action));
        if (target == null) {
            throw new BizException(2001, "当前状态不允许该操作：" + current + " - " + action,
                    HttpStatus.CONFLICT);
        }
        return target;
    }

    /** 计算服务人员的下一状态；非法流转抛 2001。 */
    public StaffStatus link(StaffStatus current, StaffAction action) {
        StaffStatus target = STAFF_LINK_TRANSITIONS.get(new Transition<>(current, action));
        if (target == null) {
            throw new BizException(2001, "服务人员当前状态不允许该操作：" + current + " - " + action,
                    HttpStatus.CONFLICT);
        }
        return target;
    }
}
