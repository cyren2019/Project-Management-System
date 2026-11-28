import { http } from './http'

export interface LatestRelease {
  version: string | null
  url: string | null
}

export const systemApi = {
  latestRelease: () => http.get<LatestRelease>('/system/latest-release').then((r) => r.data)
}
