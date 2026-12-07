import http from '../utils/request'

export const pageApps = (page: number, size: number) =>
  http.get('/admin/api/apps', { params: { page, size } })

export const listAppOptions = () => http.get('/admin/api/apps', { params: { page: 1, size: 100 } })

export const createApp = (payload: any) => http.post('/admin/api/apps', payload)

export const updateApp = (id: number, payload: any) => http.put(`/admin/api/apps/${id}`, payload)

export const updateAppStatus = (id: number, status: number) =>
  http.put(`/admin/api/apps/${id}/status`, { status })

export const resetAppSecret = (id: number) => http.post(`/admin/api/apps/${id}/reset-secret`)

export const deleteApp = (id: number) => http.delete(`/admin/api/apps/${id}`)
