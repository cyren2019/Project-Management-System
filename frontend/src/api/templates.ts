import { http } from './http'
import type { Template, TemplateField } from '@/types'

export interface TemplateFieldPayload {
  fieldKey: string
  label: string
  fieldType: string
  required: boolean
  options: string[]
  helpText?: string | null
  sortOrder?: number
}

export interface TemplatePayload {
  name: string
  fields: TemplateFieldPayload[]
}

export function toFieldPayload(field: TemplateField): TemplateFieldPayload {
  return {
    fieldKey: field.fieldKey,
    label: field.label,
    fieldType: field.fieldType,
    required: field.required,
    options: field.options ?? [],
    helpText: field.helpText,
    sortOrder: field.sortOrder
  }
}

export const templateApi = {
  published: () => http.get<Template[]>('/templates').then((r) => r.data),
  adminList: () => http.get<Template[]>('/admin/templates').then((r) => r.data),
  get: (id: number) => http.get<Template>(`/admin/templates/${id}`).then((r) => r.data),
  create: (payload: TemplatePayload) =>
    http.post<Template>('/admin/templates', payload).then((r) => r.data),
  update: (id: number, payload: TemplatePayload) =>
    http.put<Template>(`/admin/templates/${id}`, payload).then((r) => r.data),
  clone: (id: number) => http.post<Template>(`/admin/templates/${id}/clone`).then((r) => r.data),
  publish: (id: number) => http.post<Template>(`/admin/templates/${id}/publish`).then((r) => r.data),
  remove: (id: number) => http.delete(`/admin/templates/${id}`).then(() => undefined)
}
