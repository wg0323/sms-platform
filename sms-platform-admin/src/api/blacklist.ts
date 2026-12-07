import http from '../utils/request'

export const pageBlacklist = (params: { page: number; size: number }) =>
  http.get('/admin/api/blacklist', { params })

export const createBlacklist = (payload: any) => http.post('/admin/api/blacklist', payload)

export const deleteBlacklist = (id: number) => http.delete(`/admin/api/blacklist/${id}`)
