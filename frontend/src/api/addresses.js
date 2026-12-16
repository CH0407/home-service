import request from './request'

/** 客户地址簿：仅操作当前登录用户自己的地址。 */
export function listAddresses() {
    return request.get('/v1/addresses')
}

export function createAddress(payload) {
    return request.post('/v1/addresses', payload)
}

export function updateAddress(id, payload) {
    return request.put(`/v1/addresses/${id}`, payload)
}

export function deleteAddress(id) {
    return request.delete(`/v1/addresses/${id}`)
}

export function setDefaultAddress(id) {
    return request.patch(`/v1/addresses/${id}/default`)
}
