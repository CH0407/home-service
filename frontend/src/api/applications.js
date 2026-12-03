import request from './request'

/**
 * 入驻申请（旧版：GET/POST /apply、GET /my-application；
 * 管理端 GET /admin/applications、POST /admin/applications/{id}/approve|reject、POST /admin/applications/batch）。
 */
export function submitApplication(payload) {
    return request.post('/v1/staff-applications', payload)
}

export function myApplication() {
    return request.get('/v1/staff-applications/me')
}

export function listApplications(params) {
    return request.get('/v1/admin/staff-applications', { params })
}

export function getApplication(id) {
    return request.get(`/v1/admin/staff-applications/${id}`)
}

export function approveApplication(id, note) {
    return request.post(`/v1/admin/staff-applications/${id}/approval`, { note })
}

export function rejectApplication(id, note) {
    return request.post(`/v1/admin/staff-applications/${id}/rejection`, { note })
}

export function batchApplications(ids, action, note) {
    const path = action === 'approve' ? 'batch-approval' : 'batch-rejection'
    return request.post(`/v1/admin/staff-applications/${path}`, { ids, note })
}
