import http from '../utils/request'

export const pageRecords = (params: any) => http.get('/admin/api/records', { params })
