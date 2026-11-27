import axios, { type AxiosError } from 'axios'

interface ProblemDetail {
  title?: string
  detail?: string
  message?: string
  code?: string
  fieldErrors?: Record<string, string>
}

export class ApiError extends Error {
  status: number
  code: string
  fieldErrors: Record<string, string>

  constructor(status: number, code: string, message: string, fieldErrors?: Record<string, string>) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors ?? {}
  }
}

function readCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp('(^|; )' + name + '=([^;]*)'))
  return match ? decodeURIComponent(match[2]) : null
}

export async function ensureCsrf(): Promise<void> {
  await axios.get('/api/auth/csrf', { withCredentials: true })
}

export const http = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 30000
})

http.interceptors.request.use((config) => {
  const method = (config.method ?? 'get').toUpperCase()
  if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
    const token = readCookie('XSRF-TOKEN')
    if (token) {
      config.headers.set('X-XSRF-TOKEN', token)
    }
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ProblemDetail>) => {
    const status = error.response?.status ?? 0
    const data = error.response?.data
    const message = data?.detail ?? data?.message ?? error.message ?? '请求失败'
    const apiError = new ApiError(status, data?.code ?? 'REQUEST_FAILED', message, data?.fieldErrors)
    const url = error.config?.url ?? ''
    if (status === 401 && !url.startsWith('/auth/') && window.location.pathname !== '/login') {
      window.location.assign('/login')
    }
    if (status === 403 && apiError.code === 'PASSWORD_CHANGE_REQUIRED'
        && window.location.pathname !== '/change-password') {
      window.location.assign('/change-password')
    }
    return Promise.reject(apiError)
  }
)

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message
  }
  if (error instanceof Error) {
    return error.message
  }
  return '操作失败'
}
