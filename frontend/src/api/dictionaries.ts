import { http } from './http'
import type { DictCategory, DictItem, DictionaryMap } from '@/types'

export const dictionaryApi = {
  list: () => http.get<DictionaryMap>('/dictionaries').then((r) => r.data),
  adminList: (category?: DictCategory) =>
    http.get<DictItem[]>('/admin/dictionaries', { params: { category } }).then((r) => r.data),
  create: (payload: DictItem) =>
    http.post<DictItem>('/admin/dictionaries', payload).then((r) => r.data),
  update: (id: number, payload: DictItem) =>
    http.put<DictItem>(`/admin/dictionaries/${id}`, payload).then((r) => r.data),
  remove: (id: number) => http.delete(`/admin/dictionaries/${id}`).then(() => undefined)
}
