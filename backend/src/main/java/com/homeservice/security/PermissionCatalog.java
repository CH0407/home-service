package com.homeservice.security;

import java.util.List;
import java.util.Set;

/**
 * 权限常量。
 *
 * <p>交易类权限点对管理员与超级管理员永久关闭，避免既当裁判又当运动员；
 * 该排除同时用于登录返回的权限列表与请求级权限解析。</p>
 */
public final class PermissionCatalog {

    private PermissionCatalog() {
    }

    public static final Set<String> TRANSACTION_PERMISSION_CODES = Set.of(
            "order:create",
            "order:view_own",
            "order:reschedule",
            "order:cancel_quote",
            "order:cancel_own",
            "order:complete_own",
            "payment:create",
            "payment:view_own");

    /**
     * 可授予 ADMIN 的权限点，与 docs/04-权限.md 2.3 一致；治理类权限仅超级管理员持有。
     */
    public static final List<String> ADMIN_ASSIGNABLE_PERMISSION_CODES = List.of(
            "staff_application:view",
            "staff_application:review",
            "staff:manage",
            "item:create",
            "item:update",
            "item:status",
            "item:delete",
            "order:view_all",
            "order:confirm_any",
            "order:reject_any",
            "order:assign",
            "order:cancel_any",
            "order:complete_any",
            "refund:create",
            "refund:view",
            "evaluation:report_handle",
            "complaint:view",
            "complaint:handle",
            "platform:config",
            "settlement:view",
            "settlement:payout",
            "ranking:manage");
}
