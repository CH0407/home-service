import request from './request'

/** 服务人员排班与可约时段。 */
export function listMySchedules(params) {
    return request.get('/v1/staff-schedules/me', { params })
}

export function createMySchedule(payload) {
    return request.post('/v1/staff-schedules/me', payload)
}

export function deleteMySchedule(id) {
    return request.delete(`/v1/staff-schedules/me/${id}`)
}

/** 公开可约时段：date=YYYY-MM-DD，itemId + quantity 按计价规则计算服务时长。 */
export function listStaffSlots(staffId, params) {
    return request.get(`/v1/staff/${staffId}/slots`, { params })
}

/** 管理端：指定服务人员的排班维护。 */
export function listAdminSchedules(staffId, params) {
    return request.get(`/v1/admin/staff/${staffId}/schedules`, { params })
}

export function createAdminSchedule(staffId, payload) {
    return request.post(`/v1/admin/staff/${staffId}/schedules`, payload)
}

export function deleteAdminSchedule(id) {
    return request.delete(`/v1/admin/staff/schedules/${id}`)
}
