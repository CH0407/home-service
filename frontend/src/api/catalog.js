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

/** 服务人员本人信用分：总分、五维度得分与改进建议 */
export function getMyScore() {
    return request.get('/v1/me/score')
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

/** 服务人员：我的项目、草稿、提交审核 */
export function listMyItems(params) {
    return request.get('/v1/service-items/mine', { params })
}

export function createDraftItem(payload) {
    return request.post('/v1/service-items/drafts', payload)
}

export function updateDraftItem(id, payload) {
    return request.put(`/v1/service-items/${id}`, payload)
}

export function submitItem(id) {
    return request.post(`/v1/service-items/${id}/submission`)
}

/** 管理员：待审核项目、审核通过/驳回 */
export function listPendingItems(params) {
    return request.get('/v1/admin/service-items/pending', { params })
}

export function approveItem(id) {
    return request.post(`/v1/admin/service-items/${id}/approval`)
}

export function rejectItem(id, reason) {
    return request.post(`/v1/admin/service-items/${id}/rejection`, { reason })
}
