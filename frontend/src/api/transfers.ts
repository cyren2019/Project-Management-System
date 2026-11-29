import { http } from './http'
import type { CreateTransferPayload, TransferRequest } from '@/types'

export const transferApi = {
  request: (projectId: number, payload: CreateTransferPayload) =>
    http.post<TransferRequest>(`/projects/${projectId}/transfer-requests`, payload)
      .then((r) => r.data),
  pending: (projectId: number) =>
    http.get<TransferRequest | null>(`/projects/${projectId}/transfer-requests/pending`)
      .then((r) => r.data),
  accept: (id: number, password: string) =>
    http.post<TransferRequest>(`/transfer-requests/${id}/accept`, { password })
      .then((r) => r.data),
  reject: (id: number, reason?: string) =>
    http.post<TransferRequest>(`/transfer-requests/${id}/reject`, { reason })
      .then((r) => r.data),
  cancel: (id: number) =>
    http.post<TransferRequest>(`/transfer-requests/${id}/cancel`)
      .then((r) => r.data)
}
