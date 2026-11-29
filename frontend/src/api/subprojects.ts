import { http } from './http'
import type {
  CreateSubProjectPayload,
  SubProject,
  UpdateSubProjectPayload
} from '@/types'

export const subProjectApi = {
  list: (projectId: number) =>
    http.get<SubProject[]>(`/projects/${projectId}/sub-projects`).then((r) => r.data),
  create: (projectId: number, payload: CreateSubProjectPayload) =>
    http.post<SubProject>(`/projects/${projectId}/sub-projects`, payload).then((r) => r.data),
  update: (id: number, payload: UpdateSubProjectPayload) =>
    http.put<SubProject>(`/sub-projects/${id}`, payload).then((r) => r.data),
  remove: (id: number) => http.delete<void>(`/sub-projects/${id}`)
}
