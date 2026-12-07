import http from '../utils/request'

export const statsOverview = (params: any) => http.get('/admin/api/stats/overview', { params })

export const statsTrend = (params: any) => http.get('/admin/api/stats/trend', { params })
