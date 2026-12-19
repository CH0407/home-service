import request from './request'

/** 站内通知（旧版：GET /notifications、POST /notifications/read-all，未读数由 ControllerAdvice 注入） */
export function listNotifications(params) {
    return request.get('/v1/notifications', { params })
}

export function markAllRead() {
    return request.post('/v1/notifications/read-all')
}

export function markNotificationRead(id) {
    return request.post(`/v1/notifications/${id}/read`)
}

export function countUnread() {
    return request.get('/v1/notifications/unread-count')
}
