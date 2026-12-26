import request from './request'
import { getToken } from '@/utils/auth'
import { expireSession } from '@/utils/session'

// 鉴权
export const authApi = {
  login: (data) => request.post('/auth/login', data)
}

// 基础数据 CRUD 通用工厂
const crud = (base) => ({
  page: (params) => request.get(`/${base}/page`, { params }),
  list: (params) => request.get(`/${base}/list`, { params }),
  get: (id) => request.get(`/${base}/${id}`),
  add: (data) => request.post(`/${base}`, data),
  update: (data) => request.put(`/${base}`, data),
  remove: (id) => request.delete(`/${base}/${id}`)
})

export const categoryApi = crud('category')
export const batchApi = crud('batch')
export const orderApi = crud('order')
export const vehicleApi = crud('vehicle')
export const driverApi = crud('driver')
export const taskApi = crud('task')

// 质量异常(扩展查询 + 处理)
export const exceptionApi = {
  page: (params) => request.get('/exception/page', { params }),
  get: (id) => request.get(`/exception/${id}`),
  add: (data) => request.post('/exception', data),
  update: (data) => request.put('/exception', data),
  handle: (id, remark) => request.put(`/exception/handle/${id}`, null, { params: { remark } }),
  remove: (id) => request.delete(`/exception/${id}`)
}

// 数据导入与清洗
export const dataApi = {
  importSensor: (list) => request.post('/data/import/sensor', list),
  importNode: (list) => request.post('/data/import/node', list),
  importDamage: (list) => request.post('/data/import/damage', list),
  cleansing: (taskId) => request.post(`/data/cleansing/${taskId}`),
  sensorPage: (params) => request.get('/data/sensor/page', { params })
}

// 指标计算
export const metricApi = {
  calc: (taskId) => request.post(`/metric/calc/${taskId}`),
  get: (taskId) => request.get(`/metric/${taskId}`)
}

// 分析与可视化
export const analysisApi = {
  tempCurve: (taskId) => request.get(`/analysis/temp-curve/${taskId}`),
  vehicleCompare: () => request.get('/analysis/vehicle-compare'),
  batchDamage: () => request.get('/analysis/batch-damage')
}

// AI 报告
export const aiApi = {
  generate: (taskId) => request.post(`/ai/generate/${taskId}`),
  report: (taskId) => request.get(`/ai/report/${taskId}`),
  list: () => request.get('/ai/list'),
  chat: (question) => request.post('/ai/chat', { question }),
  models: () => request.get('/ai/models'),
  chatStream: (payload, handlers) => streamChat(payload, handlers)
}

/**
 * 以 fetch 消费后端的 SSE 流（POST 流无法使用 EventSource）
 * @param payload {question, model, history}
 * @param handlers {onThinking, onContent, onDone}
 */
async function streamChat({ question, model, history }, { onThinking, onContent, onDone } = {}) {
  const res = await fetch('/api/ai/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: 'Bearer ' + getToken()
    },
    body: JSON.stringify({ question, model, history })
  })
  if (!res.ok) {
    if (res.status === 401) {
      expireSession()
      throw new Error('登录状态失效，请重新登录')
    }
    throw new Error(res.status === 403 ? '无权限执行此操作' : `请求失败(${res.status})`)
  }
  if (!res.body) throw new Error('当前浏览器不支持流式响应')

  const reader = res.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const blocks = buffer.split('\n\n')
    buffer = blocks.pop()
    for (const block of blocks) {
      let event = 'message'
      let data = ''
      for (const line of block.split('\n')) {
        if (line.startsWith('event:')) event = line.slice(6).trim()
        else if (line.startsWith('data:')) data += line.slice(5).trim()
      }
      if (!data) continue
      const chunk = JSON.parse(data)
      if (event === 'thinking') onThinking?.(chunk.text || '')
      else if (event === 'content') onContent?.(chunk.text || '')
      else if (event === 'error') throw new Error(chunk.message || 'AI 调用失败')
      else if (event === 'done') onDone?.()
    }
  }
}

// 批次追踪
export const trackingApi = {
  trackBatch: (batchId) => request.get(`/tracking/batch/${batchId}`)
}

// 导出(返回 blob 流)
export const exportApi = {
  metric: () => request.get('/export/metric', { responseType: 'blob' }),
  exception: () => request.get('/export/exception', { responseType: 'blob' }),
  tracking: (batchId) => request.get(`/export/tracking/${batchId}`, { responseType: 'blob' })
}
