import request from './request'

/**
 * 数据看板（旧版：GET /statistics、GET /admin 服务端渲染统计）。
 * 新接口建议返回：核心指标 + 状态分布 + 分类占比 + 近 6 个月金额 + Top5 项目。
 */
export function fetchOverview() {
    return request.get('/v1/statistics/overview')
}

/** 工作台摘要（旧版 dashboard 的 4 张统计卡 + 最新订单/预约/通知） */
export function fetchDashboard() {
    return request.get('/v1/dashboard')
}
