import http from '../utils/request'

export const listChannels = () => http.get('/admin/api/channels')

export const createChannel = (payload: any) => http.post('/admin/api/channels', payload)

export const updateChannel = (id: number, payload: any) =>
  http.put(`/admin/api/channels/${id}`, payload)

export const updateChannelStatus = (id: number, status: number) =>
  http.put(`/admin/api/channels/${id}/status`, { status })

export const deleteChannel = (id: number) => http.delete(`/admin/api/channels/${id}`)
