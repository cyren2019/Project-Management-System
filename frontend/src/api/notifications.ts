import { http } from './http'
import type { NotificationItem, PageResult } from '@/types'

export const notificationApi = {
  list: (params: { unreadOnly?: boolean; page?: number; size?: number }) =>
    http.get<PageResult<NotificationItem>>('/notifications', { params }).then((r) => r.data),
  unreadCount: () =>
    http.get<{ count: number }>('/notifications/unread-count').then((r) => r.data.count),
  markRead: (id: number) => http.post<void>(`/notifications/${id}/read`),
  markAllRead: () => http.post<void>('/notifications/read-all')
}
