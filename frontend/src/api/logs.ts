import { http } from './http'
import type { LogCategory, LogItem, PageResult } from '@/types'

export interface LogQueryParams {
  categories?: string
  projectId?: number
  from?: string
  to?: string
  keyword?: string
  page?: number
  size?: number
}

export const logApi = {
  categories: () =>
    http.get<{ categories: LogCategory[] }>('/logs/categories')
      .then((r) => r.data.categories),
  list: (params: LogQueryParams) =>
    http.get<PageResult<LogItem>>('/logs', { params }).then((r) => r.data)
}
