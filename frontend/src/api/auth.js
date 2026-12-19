import request from './request'

/**
 * 认证接口（旧版：POST /login、POST /register 走 Session 302；
 * 新版改为一律 JSON + Token，见 docs/05-接口清单.md）。
 */
export function login(payload) {
    // 旧字段 username/password → 新字段 account/password（account 支持手机号或用户名）
    return request.post('/v1/auth/tokens', {
        account: payload.account,
        password: payload.password,
    })
}

export function register(payload) {
    return request.post('/v1/auth/accounts', payload)
}

/** 获取手机号验证码；dev/test 会返回明确标识的测试验证码。 */
export function sendPhoneCode(payload) {
    return request.post('/v1/auth/phone-codes', payload)
}

export function fetchMe() {
    return request.get('/v1/users/me')
}

export function logout() {
    return request.delete('/v1/auth/tokens/current')
}
