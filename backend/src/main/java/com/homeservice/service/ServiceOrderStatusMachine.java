package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.entity.enums.OrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 订单状态机配置表，允许的流转以 docs/03-数据库.md 5.2 为准。
 *
 * <p>待确认 → 已确认 / 已拒绝 / 已取消；已确认 → 服务中 / 已取消或改派回待确认；
 * 服务中 → 已完成；已拒绝 → 待确认（改派）；已完成与已取消为终态。
 * 服务中必须先上传现场照片才能进入，因此已确认不能直接跳已完成。非法流转统一抛 {@code code=80002}。</p>
 */
@Component
public class ServiceOrderStatusMachine {

    /** 订单状态动作。 */
    public enum Action {
        CONFIRM, START, REJECT, CANCEL, SUBMIT_COMPLETE, CONFIRM_COMPLETE, REASSIGN
    }

    private record Transition(OrderStatus from, Action action) {
    }

    private static final Map<Transition, OrderStatus> TRANSITIONS = Map.of(
            new Transition(OrderStatus.PENDING_CONFIRM, Action.CONFIRM), OrderStatus.CONFIRMED,
            new Transition(OrderStatus.PENDING_CONFIRM, Action.REJECT), OrderStatus.REJECTED,
            new Transition(OrderStatus.PENDING_CONFIRM, Action.CANCEL), OrderStatus.CANCELLED,
            new Transition(OrderStatus.PENDING_CONFIRM, Action.REASSIGN), OrderStatus.PENDING_CONFIRM,
            new Transition(OrderStatus.CONFIRMED, Action.REASSIGN), OrderStatus.PENDING_CONFIRM,
            new Transition(OrderStatus.CONFIRMED, Action.START), OrderStatus.IN_SERVICE,
            new Transition(OrderStatus.CONFIRMED, Action.CANCEL), OrderStatus.CANCELLED,
            new Transition(OrderStatus.IN_SERVICE, Action.SUBMIT_COMPLETE), OrderStatus.COMPLETION_PENDING,
            new Transition(OrderStatus.COMPLETION_PENDING, Action.CONFIRM_COMPLETE), OrderStatus.COMPLETED,
            new Transition(OrderStatus.REJECTED, Action.REASSIGN), OrderStatus.PENDING_CONFIRM
    );

    /** 计算下一状态；非法流转抛 80002。 */
    public OrderStatus transit(OrderStatus current, Action action) {
        OrderStatus target = TRANSITIONS.get(new Transition(current, action));
        if (target == null) {
            throw new BizException(80002, "当前订单状态不允许该操作：" + current + " - " + action,
                    HttpStatus.CONFLICT);
        }
        return target;
    }
}
