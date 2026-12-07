import http from '../utils/request'

export const login = (username: string, password: string) =>
  http.post('/admin/api/auth/login', { username, password })

export const me = () => http.get('/admin/api/auth/me')
