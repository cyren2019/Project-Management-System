import { http } from './http'
import type { DashboardActivity, DashboardSummary } from '@/types'

export const dashboardApi = {
  summary: () => http.get<DashboardSummary>('/dashboard/summary').then((r) => r.data),
  activities: (limit = 30) =>
    http.get<DashboardActivity[]>('/dashboard/activities', { params: { limit } })
      .then((r) => r.data)
}
