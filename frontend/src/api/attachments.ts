import { http } from './http'
import type { AttachmentItem } from '@/types'

export const attachmentApi = {
  upload: (milestoneId: number, file: File, onProgress?: (percent: number) => void) => {
    const form = new FormData()
    form.append('file', file)
    return http.post<AttachmentItem>(`/milestones/${milestoneId}/attachments`, form, {
      onUploadProgress: (event) => {
        if (onProgress && event.total) {
          onProgress(Math.round((event.loaded * 100) / event.total))
        }
      }
    }).then((r) => r.data)
  },
  remove: (id: number) => http.delete<void>(`/attachments/${id}`),
  download: async (id: number, fileName: string) => {
    const response = await http.get<Blob>(`/attachments/${id}/download`, { responseType: 'blob' })
    const url = window.URL.createObjectURL(response.data)
    const link = document.createElement('a')
    link.href = url
    link.download = fileName
    document.body.appendChild(link)
    link.click()
    link.remove()
    window.URL.revokeObjectURL(url)
  }
}
