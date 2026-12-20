import axios from 'axios'
import request from './request'
import { notifySessionExpired, readToken } from '@/utils/session'

/** 管理端数据查看与导出接口（仅 ADMIN / SUPER_ADMIN 可访问） */
export function listDataDatasets() {
  return request.get('/v1/admin/data/datasets')
}

export function listDatasetRows(dataset, params) {
  return request.get(`/v1/admin/data/${dataset}/rows`, { params })
}

/**
 * 导出文件：使用独立 axios 请求以获取 Content-Disposition / 导出条数响应头，
 * 同时支持下载进度回调与 Blob 错误解析。
 */
export async function exportDataset(dataset, params, onProgress) {
  const token = readToken()
  try {
    const response = await axios.get(`/api/v1/admin/data/${dataset}/export`, {
      params,
      responseType: 'blob',
      timeout: 0,
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      onDownloadProgress: (event) => {
        if (!onProgress) return
        const total = Number(event.total) || 0
        const loaded = Number(event.loaded) || 0
        let percent = null
        if (total > 0) {
          percent = Math.min(99, Math.floor((loaded / total) * 100))
        } else if (loaded > 0) {
          // 后端流式输出时浏览器通常拿不到 Content-Length，按已接收字节估算进度
          percent = Math.min(92, Math.round(10 + Math.log10(loaded / 1024 + 1) * 25))
        }
        onProgress({ loaded, total, percent })
      },
    })
    const headers = response.headers || {}
    const disposition = headers['content-disposition'] || headers['Content-Disposition'] || ''
    const count = Number(headers['x-export-count'] || headers['X-Export-Count'] || 0)
    return {
      blob: response.data,
      filename: parseFilename(disposition),
      count,
    }
  } catch (error) {
    const status = error.response?.status
    if (status === 401) {
      notifySessionExpired('登录已失效，请重新登录')
      throw new Error('登录已失效，请重新登录')
    }
    let message = ''
    const data = error.response?.data
    if (data instanceof Blob) {
      try {
        const text = await data.text()
        const body = JSON.parse(text)
        message = body?.message || ''
      } catch {
        // 忽略非 JSON 错误体
      }
    } else if (data && typeof data === 'object') {
      message = data.message || ''
    }
    if (!message) {
      if (status === 403) message = '没有访问权限'
      else if (status) message = `导出失败（HTTP ${status}）`
      else message = '网络异常，请确认后端服务已启动'
    }
    throw new Error(message)
  }
}

function parseFilename(disposition) {
  if (!disposition) return ''
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
  if (encoded) {
    try {
      return decodeURIComponent(encoded[1].trim().replace(/^"|"$/g, ''))
    } catch {
      // 回退到普通 filename
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(disposition)
  return plain ? plain[1] : ''
}
