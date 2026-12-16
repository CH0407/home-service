import request from './request'

/**
 * 投诉工单：已完成订单不支持退款，客户提交投诉后由客服给出解决方案与补偿方式。
 * 见 docs/05-接口清单.md「投诉」一节。
 */

/** 客户：对已完成（或已取消且已支付）订单提交投诉 */
export function createComplaint(orderId, payload) {
    return request.post(`/v1/orders/${orderId}/complaints`, payload)
}

/** 客户：我提交的投诉记录 */
export function listMyComplaints(params) {
    return request.get('/v1/me/complaints', { params })
}

/** 管理端：投诉工单列表（按状态筛选） */
export function listAdminComplaints(params) {
    return request.get('/v1/admin/complaints', { params })
}

/** 管理端：处理投诉，记录解决方案与补偿方式 */
export function handleComplaint(id, payload) {
    return request.post(`/v1/admin/complaints/${id}/handling`, payload)
}
