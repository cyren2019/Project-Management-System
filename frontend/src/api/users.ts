import { http } from './http'
import type { GlobalRole, PageResult, User, UserLookupItem, UserStatus } from '@/types'

export interface UserCreatePayload {
  username: string
  password: string
  displayName: string
  email?: string | null
  phone?: string | null
  globalRole: GlobalRole
}

export interface UserUpdatePayload {
  displayName: string
  email?: string | null
  phone?: string | null
  globalRole?: GlobalRole
  status?: UserStatus
  currentPassword?: string
}

export const userApi = {
  list: (params: { keyword?: string; page?: number; size?: number }) =>
    http.get<PageResult<User>>('/admin/users', { params }).then((r) => r.data),
  create: (payload: UserCreatePayload) =>
    http.post<User>('/admin/users', payload).then((r) => r.data),
  update: (id: number, payload: UserUpdatePayload) =>
    http.patch<User>(`/admin/users/${id}`, payload).then((r) => r.data),
  resetPassword: (id: number, newPassword: string) =>
    http.post<void>(`/admin/users/${id}/reset-password`, { newPassword }),
  lookup: (keyword?: string) =>
    http.get<UserLookupItem[]>('/users/lookup', { params: { keyword } }).then((r) => r.data)
}
