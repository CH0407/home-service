import request from './request'

/** 服务人员（旧版：GET /staffs 列表、POST /staffs/save 表单、POST /staffs/delete/{id}） */
export function listStaff(params) {
    return request.get('/v1/staff', { params })
}

export function getStaff(id) {
    return request.get(`/v1/staff/${id}`)
}

export function listAdminStaff(params) {
    return request.get('/v1/admin/staff', { params })
}

export function getAdminStaff(id) {
    return request.get(`/v1/admin/staff/${id}`)
}

export function createStaff(payload) {
    return request.post('/v1/admin/staff', payload)
}

export function updateStaff(id, payload) {
    return request.put(`/v1/admin/staff/${id}`, payload)
}

export function deleteStaff(id) {
    return request.delete(`/v1/admin/staff/${id}`)
}
