import { http } from './http'
import type { ProjectFolder } from '@/types'

export const folderApi = {
  list: () => http.get<ProjectFolder[]>('/folders').then((r) => r.data),
  rename: (id: number, name: string) =>
    http.patch<ProjectFolder>(`/folders/${id}`, { name }).then((r) => r.data),
  remove: (id: number) => http.delete(`/folders/${id}`).then(() => undefined)
}
