import { http } from './http'
import type { PublicSettings } from '@/types'

export const settingApi = {
  publicSettings: () => http.get<PublicSettings>('/settings/public').then((r) => r.data),
  adminGet: () => http.get<Record<string, unknown>>('/admin/settings').then((r) => r.data),
  adminUpdate: (values: Record<string, unknown>) =>
    http.put<Record<string, unknown>>('/admin/settings', values).then((r) => r.data)
}
