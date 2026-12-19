import request from './request'

/** 服务人员收入与结算明细。 */
export function listAdminIncomes(params) {
    return request.get('/v1/admin/staff-incomes', { params })
}

export function getAdminIncomeSummary(params) {
    return request.get('/v1/admin/staff-incomes/summary', { params })
}

export function listMyIncomes(params) {
    return request.get('/v1/me/incomes', { params })
}

/** 管理员登记线下打款，不调用第三方转账。 */
export function registerAdminIncomePayout(id, payload) {
    return request.post(`/v1/admin/staff-incomes/${id}/payout`, payload)
}
