import request from './request'

/**
 * 预约单（旧版：GET /appointments、POST /appointments/save、POST /appointments/delete/{id}）。
 * 注意：预约单是否与订单合并尚未确认（docs/01 待确认问题 6），此处按旧结构保留独立资源。
 */
export function listAppointments(params) {
    return request.get('/v1/appointments', { params })
}

export function getAppointment(id) {
    return request.get(`/v1/appointments/${id}`)
}

export function createAppointment(payload) {
    return request.post('/v1/appointments', payload)
}

export function updateAppointment(id, payload) {
    return request.put(`/v1/appointments/${id}`, payload)
}

export function deleteAppointment(id) {
    return request.delete(`/v1/appointments/${id}`)
}

/** 预约转订单：可补选项目 itemId、可选人员 staffId，serviceStartAt 为精确上门时间 */
export function convertAppointment(id, payload) {
    return request.post(`/v1/appointments/${id}/convert`, payload)
}
