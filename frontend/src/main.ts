import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import './styles/main.scss'
import App from './App.vue'
import router from './router'
import { ensureCsrf } from './api/http'
import { useAuthStore } from './stores/auth'

async function bootstrap() {
  await ensureCsrf().catch(() => undefined)
  const app = createApp(App)
  app.use(createPinia())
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
