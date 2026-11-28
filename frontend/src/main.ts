import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import './styles/main.scss'
import App from './App.vue'
import router from './router'
import { ensureCsrf } from './api/http'
import { useAuthStore } from './stores/auth'
import { useThemeStore } from './stores/theme'
import { i18n } from './i18n'

async function bootstrap() {
  await ensureCsrf().catch(() => undefined)
  const app = createApp(App)
  app.use(createPinia())
  // 在挂载前应用主题，避免首屏闪白
  useThemeStore()
  app.use(i18n)
  app.use(router)
  app.use(ElementPlus, { locale: zhCn })
  for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
    app.component(key, component)
  }
  const auth = useAuthStore()
  await auth.initialize()
  app.mount('#app')
}

void bootstrap()
