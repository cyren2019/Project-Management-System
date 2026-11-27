import { http } from './http'
import type {
  CreateMilestonePayload,
  MilestoneDetail,
  MilestoneStatus,
  MilestoneSummary,
  UpdateMilestonePayload
} from '@/types'

export const milestoneApi = {
  list: (projectId: number) =>
    http.get<MilestoneSummary[]>(`/projects/${projectId}/milestones`).then((r) => r.data),
  create: (projectId: number, payload: CreateMilestonePayload) =>
    http.post<MilestoneDetail>(`/projects/${projectId}/milestones`, payload).then((r) => r.data),
  detail: (id: number) => http.get<MilestoneDetail>(`/milestones/${id}`).then((r) => r.data),
  update: (id: number, payload: UpdateMilestonePayload) =>
    http.put<MilestoneDetail>(`/milestones/${id}`, payload).then((r) => r.data),
  patchStatus: (id: number, status: MilestoneStatus, version?: number, completedDate?: string) =>
    http.patch<MilestoneDetail>(`/milestones/${id}/status`, { status, version, completedDate })
      .then((r) => r.data),
  remove: (id: number) => http.delete<void>(`/milestones/${id}`)
}
