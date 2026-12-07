import http from '../utils/request'

export const listTemplates = (appId: string | number) =>
  http.get('/admin/api/templates', { params: { appId } })

export const createTemplate = (payload: any) => http.post('/admin/api/templates', payload)

export const bindTemplateChannels = (templateId: number, payload: any) =>
  http.post(`/admin/api/templates/${templateId}/channels`, payload)
