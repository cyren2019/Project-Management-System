/// <reference types="vite/client" />

declare module 'virtual:pms-version' {
  const version: string
  export default version
}

declare module '*.vue' {
  import type { DefineComponent } from 'vue'
  const component: DefineComponent<Record<string, unknown>, Record<string, unknown>, unknown>
  export default component
}
