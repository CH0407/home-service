import request from './request'

/** 审计/审核日志（旧版：GET /admin/logs 服务端渲染） */
export function listAuditLogs(params) {
    return request.get('/v1/admin/audit-logs', { params })
}

export function getAuditLog(id) {
    return request.get(`/v1/admin/audit-logs/${id}`)
}

/** 管理员账号管理与授权（仅超级管理员） */
export function listAdminAccounts(params) {
    return request.get('/v1/admin/accounts', { params })
}

export function createAdminAccount(payload) {
    return request.post('/v1/admin/accounts', payload)
}

export function updateAdminPermissions(id, permissionCodes) {
    return request.put(`/v1/admin/accounts/${id}/permissions`, { permissionCodes })
}

export function listAssignablePermissions() {
    return request.get('/v1/admin/permissions')
}

/** 排名权重配置：查看管理员/超管，修改仅超管 */
export function getRankingConfig() {
    return request.get('/v1/admin/ranking-config')
}

export function updateRankingWeights(payload) {
    return request.put('/v1/admin/ranking-config', payload)
}

/** 订单退款（管理端，旧版无对应页面） */
export function listRefunds(orderId) {
    return request.get(`/v1/admin/orders/${orderId}/refunds`)
}

export function createRefund(orderId, payload) {
    return request.post(`/v1/admin/orders/${orderId}/refunds`, payload)
}
