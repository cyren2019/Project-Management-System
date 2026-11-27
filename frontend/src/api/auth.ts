import { http } from './http'
import type { User } from '@/types'

export interface CsrfResponse {
  token: string
  headerName: string
  parameterName: string
}

export const authApi = {
  csrf: () => http.get<CsrfResponse>('/auth/csrf').then((r) => r.data),
  login: (username: string, password: string) =>
    http.post<User>('/auth/login', { username, password }).then((r) => r.data),
  logout: () => http.post<void>('/auth/logout'),
  me: () => http.get<User>('/auth/me').then((r) => r.data),
  changePassword: (oldPassword: string, newPassword: string) =>
    http.post<User>('/auth/change-password', { oldPassword, newPassword }).then((r) => r.data)
}
