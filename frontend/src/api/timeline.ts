import { http } from './http'
import type { TimelineResponse } from '@/types'

export interface TimelineQuery {
  from: string
  to: string
  keyword?: string
  type?: string
  status?: string
  filterFrom?: string
  filterTo?: string
}

export const timelineApi = {
  get: (params: TimelineQuery) =>
    http.get<TimelineResponse>('/timeline', { params }).then((r) => r.data)
}
