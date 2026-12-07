import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '', withCredentials: true })

http.interceptors.request.use(async (cfg) => {
  const method = (cfg.method || 'get').toLowerCase()
  if (!['post', 'put', 'patch'].includes(method)) {
    return cfg
  }
  const payload = typeof cfg.data === 'string' ? cfg.data : JSON.stringify(cfg.data ?? {})
  const bytes = new TextEncoder().encode(payload)
  const hash = await crypto.subtle.digest('SHA-256', bytes)
  const base64 = btoa(String.fromCharCode(...new Uint8Array(hash)))
  cfg.data = payload
  cfg.headers = cfg.headers ?? {}
  ;(cfg.headers as any)['Content-Type'] = 'application/json'
  ;(cfg.headers as any)['Content-Digest'] = `sha-256=:${base64}:`
  ;(cfg.headers as any)['Idempotency-Key'] = newKey()
  return cfg
})

function newKey(): string {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  const bytes = new Uint8Array(16)
  crypto.getRandomValues(bytes)
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
}

http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && typeof body.code === 'number' && body.code !== 0) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message))
    }
    return body
  },
  (err) => {
    if (err.response?.status === 401) {
      window.location.hash = '#/login'
    }
    ElMessage.error(err.response?.data?.message || err.message)
    return Promise.reject(err)
  }
)

export default http
