import request from './request'

/**
 * 订单（旧版：GET /orders、POST /orders/save、POST /orders/status/{id}、POST /orders/delete/{id}）
 * 新版按状态机拆成确认/拒绝/取消/完成等动作接口，见 docs/05-接口清单.md 第三节。
 */
export function listOrders(params) {
    return request.get('/v1/orders', { params })
}

export function getOrder(id) {
    return request.get(`/v1/orders/${id}`)
}

export function createOrder(payload) {
    return request.post('/v1/orders', payload)
}

export function confirmOrder(id) {
    return request.post(`/v1/orders/${id}/confirmation`)
}

export function rejectOrder(id, reason) {
    return request.post(`/v1/orders/${id}/rejection`, { reason })
}

export function cancelOrder(id, payload) {
    return request.post(`/v1/orders/${id}/cancellations`, payload)
}

export function completeOrder(id) {
    return request.post(`/v1/orders/${id}/completion`)
}

export function rescheduleOrder(id, serviceStartAt) {
    return request.patch(`/v1/orders/${id}/service-time`, { serviceStartAt })
}

export function deleteOrder(id) {
    return request.delete(`/v1/admin/orders/${id}`)
}

/** 管理端：全部订单 / 详情 / 改派 */
export function listAllOrders(params) {
    return request.get('/v1/admin/orders', { params })
}

export function getAdminOrderDetail(id) {
    return request.get(`/v1/admin/orders/${id}`)
}

export function reassignOrder(id, staffId) {
    return request.patch(`/v1/admin/orders/${id}/assignee`, { staffId })
}

/** 支付：仅已确认订单可支付，不改变订单状态 */
export function createPayment(id, channel) {
    return request.post(`/v1/orders/${id}/payments`, { channel })
}

/** 评价：仅已完成订单可评价 */
export function createEvaluation(id, payload) {
    return request.post(`/v1/orders/${id}/evaluations`, payload)
}
