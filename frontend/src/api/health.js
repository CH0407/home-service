import request from './request'

/** 健康检查：GET /api/health -> { status, time } */
export function getHealth() {
  return request.get('/health')
}
