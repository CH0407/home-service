import request from './request'

/** 平台参数中心（管理端）。 */
export function listPlatformConfigs() {
    return request.get('/v1/admin/platform-configs')
}

export function updatePlatformConfig(key, configValue) {
    return request.put(`/v1/admin/platform-configs/${key}`, { configValue })
}
