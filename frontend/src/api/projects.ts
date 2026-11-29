import { http } from './http'
import type {
  CreateProjectPayload,
  PageResult,
  ProjectActivity,
  ProjectDetail,
  ProjectListItem,
  ProjectMember,
  ProjectQueryParams,
  ProjectRole,
  ProjectStatus,
  UpdateProjectPayload
} from '@/types'

export const projectApi = {
  list: (params: ProjectQueryParams) =>
    http.get<PageResult<ProjectListItem>>('/projects', { params }).then((r) => r.data),
  create: (payload: CreateProjectPayload) =>
    http.post<ProjectDetail>('/projects', payload).then((r) => r.data),
  detail: (id: number) => http.get<ProjectDetail>(`/projects/${id}`).then((r) => r.data),
  update: (id: number, payload: UpdateProjectPayload) =>
    http.put<ProjectDetail>(`/projects/${id}`, payload).then((r) => r.data),
  patchStatus: (id: number, status: ProjectStatus, version?: number) =>
    http.patch<ProjectDetail>(`/projects/${id}/status`, { status, version }).then((r) => r.data),
  archive: (id: number, version?: number) =>
    http.post<ProjectDetail>(`/projects/${id}/archive`, { version }).then((r) => r.data),
  restore: (id: number, version?: number) =>
    http.post<ProjectDetail>(`/projects/${id}/restore`, { version }).then((r) => r.data),
  members: (id: number) =>
    http.get<ProjectMember[]>(`/projects/${id}/members`).then((r) => r.data),
  activities: (id: number, limit = 50) =>
    http.get<ProjectActivity[]>(`/projects/${id}/activities`, { params: { limit } })
      .then((r) => r.data),
  addMember: (id: number, userId: number, projectRole: ProjectRole) =>
    http.post<ProjectMember[]>(`/projects/${id}/members`, { userId, projectRole })
      .then((r) => r.data),
  updateMember: (id: number, userId: number, projectRole: ProjectRole,
                 currentPassword?: string) =>
    http.patch<ProjectMember[]>(`/projects/${id}/members/${userId}`,
      { projectRole, currentPassword })
      .then((r) => r.data),
  removeMember: (id: number, userId: number) =>
    http.delete<ProjectMember[]>(`/projects/${id}/members/${userId}`).then((r) => r.data)
}
