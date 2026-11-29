/// <reference types="vitest" />
import { defineConfig, type Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'node:path'
import { readFileSync } from 'node:fs'

const apiTarget = process.env.VITE_API_TARGET ?? 'http://localhost:8080'
const pkg = JSON.parse(
  readFileSync(new URL('./package.json', import.meta.url), 'utf-8')
) as { version: string }

// define 只在构建期替换，开发服务器不会替换 .vue 里的标识符，
// 因此版本号走虚拟模块，开发与构建行为一致。
function versionModule(version: string): Plugin {
  const id = 'virtual:pms-version'
  const resolved = '\0' + id
  return {
    name: 'pms-version',
    resolveId: (source) => (source === id ? resolved : null),
    load: (source) =>
      source === resolved ? `export default ${JSON.stringify(version)}` : null
  }
}

export default defineConfig({
  plugins: [vue(), versionModule(pkg.version)],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src')
    }
  },
  server: {
    port: 8088,
    strictPort: true,
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true
      }
    }
  },
  test: {
    environment: 'jsdom',
    globals: true
  }
})
