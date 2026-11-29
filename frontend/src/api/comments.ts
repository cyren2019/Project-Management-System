import { http } from './http'
import type { ProjectComment } from '@/types'

export const commentApi = {
  list: (projectId: number) =>
    http.get<ProjectComment[]>(`/projects/${projectId}/comments`).then((r) => r.data),
  create: (projectId: number, content: string) =>
    http.post<ProjectComment>(`/projects/${projectId}/comments`, { content })
      .then((r) => r.data),
  remove: (projectId: number, commentId: number) =>
    http.delete<void>(`/projects/${projectId}/comments/${commentId}`)
}
