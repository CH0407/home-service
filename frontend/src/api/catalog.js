import request from './request'

/** 服务分类 + 服务项目（旧版：GET /items 服务端渲染，POST /items/save 表单提交） */
export function listCategories() {
    return request.get('/v1/service-categories')
}

export function listItems(params) {
    return request.get('/v1/service-items', { params })
}

export function getItem(id) {
    return request.get(`/v1/service-items/${id}`)
}

export function listAdminItems(params) {
    return request.get('/v1/admin/service-items', { params })
}

export function getAdminItem(id) {
    return request.get(`/v1/admin/service-items/${id}`)
}

export function createItem(payload) {
    return request.post('/v1/admin/service-items', payload)
}

export function updateItem(id, payload) {
    return request.put(`/v1/admin/service-items/${id}`, payload)
}

export function updateItemStatus(id, status) {
    return request.patch(`/v1/admin/service-items/${id}/status`, { status })
}

export function deleteItem(id) {
    return request.delete(`/v1/admin/service-items/${id}`)
}
