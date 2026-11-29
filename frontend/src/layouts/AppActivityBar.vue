<template>
  <nav class="activity-bar" aria-label="主导航">
    <div class="activity-top">
      <el-tooltip
        v-for="item in items"
        :key="item.name"
        :content="t(item.labelKey)"
        placement="right"
        :show-after="300"
      >
        <router-link
          :to="item.to"
          class="activity-item"
          :class="{ active: activeName === item.name }"
          :aria-label="t(item.labelKey)"
          :title="t(item.labelKey)"
        >
          <el-badge
            v-if="item.name === 'notifications'"
            :value="notifications.unreadCount"
            :max="99"
            :hidden="notifications.unreadCount === 0"
            class="activity-badge"
          >
            <el-icon :size="20"><Bell /></el-icon>
          </el-badge>
          <el-icon v-else :size="20"><component :is="item.icon" /></el-icon>
        </router-link>
      </el-tooltip>
    </div>

    <div class="activity-bottom">
      <el-dropdown trigger="click" @command="onLocaleCommand">
        <button
          type="button"
          class="activity-item"
          :title="t('app.language')"
          :aria-label="t('app.language')"
        >
          <svg viewBox="0 0 24 24" width="19" height="19" aria-hidden="true">
            <circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="1.6" />
            <ellipse cx="12" cy="12" rx="4" ry="9" fill="none" stroke="currentColor" stroke-width="1.6" />
            <path d="M3.5 9h17M3.5 15h17" fill="none" stroke="currentColor" stroke-width="1.6" />
          </svg>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item
              v-for="item in SUPPORTED_LOCALES"
              :key="item.value"
              :command="item.value"
            >
              {{ item.label }}
              <el-icon v-if="locale === item.value" class="pms-swatch-check"><Check /></el-icon>
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>

      <el-dropdown trigger="click" @command="onThemeCommand">
        <button
          type="button"
          class="activity-item"
          :title="t('app.theme')"
          :aria-label="t('app.theme')"
        >
          <el-icon :size="19"><Brush /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item
              v-for="item in THEME_OPTIONS"
              :key="item.value"
              :command="item.value"
            >
              <span class="pms-swatch" :style="{ background: item.swatch }" />
              {{ themeLabel(item.value) }}
              <el-icon v-if="theme.theme === item.value" class="pms-swatch-check"><Check /></el-icon>
            </el-dropdown-item>
            <el-dropdown-item divided command="light">{{ t('app.lightMode') }}</el-dropdown-item>
            <el-dropdown-item command="dark">{{ t('app.darkMode') }}</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>

      <button
        type="button"
        class="activity-item"
        :title="theme.mode === 'dark' ? t('app.switchToLight') : t('app.switchToDark')"
        :aria-label="theme.mode === 'dark' ? t('app.switchToLight') : t('app.switchToDark')"
        @click="theme.toggleMode()"
      >
        <el-icon :size="19">
          <Sunny v-if="theme.mode === 'dark'" />
          <Moon v-else />
        </el-icon>
      </button>

      <el-dropdown trigger="click" @command="onUserCommand">
        <button
          type="button"
          class="activity-item account-item"
          :title="userLabel"
          :aria-label="userLabel"
        >
          <span class="user-avatar">{{ avatarText }}</span>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item disabled>
              {{ roleLabel }}
            </el-dropdown-item>
            <template v-if="auth.isSysAdmin">
              <li class="pms-menu-group">{{ t('nav.admin') }}</li>
              <el-dropdown-item
                v-for="item in ADMIN_MENU"
                :key="item.command"
                :command="`admin:${item.command}`"
              >
                {{ t(item.labelKey) }}
              </el-dropdown-item>
            </template>
            <el-dropdown-item divided command="password">{{ t('auth.changePassword') }}</el-dropdown-item>
            <el-dropdown-item command="logout">{{ t('auth.logout') }}</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </nav>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  Bell,
  Brush,
  Check,
  Document,
  Monitor,
  Moon,
  Sunny,
  TrendCharts
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { THEME_OPTIONS, useThemeStore, type ThemeName } from '@/stores/theme'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'
import { GLOBAL_ROLE_LABELS } from '@/constants'

/** 后台管理入口挂在系统管理员的下拉菜单里。 */
const ADMIN_MENU = [
  { command: 'users', labelKey: 'nav.users' },
  { command: 'dictionaries', labelKey: 'nav.dictionaries' },
  { command: 'templates', labelKey: 'nav.templates' },
  { command: 'settings', labelKey: 'nav.settings' }
] as const

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()
const theme = useThemeStore()

const items = [
  { name: 'workspace', to: '/', icon: Monitor, labelKey: 'nav.workspace' },
  { name: 'dashboard', to: '/dashboard', icon: TrendCharts, labelKey: 'nav.dashboard' },
  { name: 'notifications', to: '/notifications', icon: Bell, labelKey: 'nav.notifications' },
  { name: 'logs', to: '/logs', icon: Document, labelKey: 'nav.logs' }
]

const activeName = computed(() => {
  if (route.name === 'dashboard' || route.name === 'notifications' || route.name === 'logs') {
    return route.name
  }
  return 'workspace'
})

const avatarText = computed(() => (auth.user?.displayName ?? '?').slice(0, 1))
const roleLabel = computed(() =>
  auth.user ? GLOBAL_ROLE_LABELS[auth.user.globalRole] : '')
const userLabel = computed(() =>
  auth.user ? `${auth.user.displayName} · ${roleLabel.value}` : t('auth.logout'))

function onLocaleCommand(command: string) {
  setLocale(command as AppLocale)
}

function onThemeCommand(command: string) {
  if (command === 'light' || command === 'dark') {
    theme.setMode(command)
    return
  }
  theme.setTheme(command as ThemeName)
}

function themeLabel(value: ThemeName) {
  if (value === 'pine') {
    return t('app.themePine')
  }
  return value === 'clay' ? t('app.themeClay') : t('app.themeIndigo')
}

async function onUserCommand(command: string) {
  if (command.startsWith('admin:')) {
    void router.push(`/admin/${command.slice('admin:'.length)}`)
    return
  }
  if (command === 'password') {
    void router.push('/change-password')
    return
  }
  if (command === 'logout') {
    try {
      await auth.logout()
    } catch {
      ElMessage.warning(t('auth.logoutFailed'))
    }
    notifications.stopPolling()
    void router.push('/login')
  }
}
</script>

<style scoped lang="scss">
.activity-bar {
  flex: 0 0 48px;
  width: 48px;
  display: flex;
  flex-direction: column;
  align-items: center;
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  z-index: 15;
}

.activity-top {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  width: 100%;
  padding-top: 6px;
}

.activity-bottom {
  margin-top: auto;
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 6px 0;
  border-top: 1px solid var(--pms-border);
}

.activity-item {
  position: relative;
  width: 48px;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--pms-muted);
  text-decoration: none;
  font: inherit;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.activity-item:hover {
  background: var(--pms-fill);
  color: var(--pms-text-strong);
}

.activity-item.active {
  background: var(--pms-primary-soft);
  color: var(--pms-primary);
  box-shadow: inset 2px 0 0 var(--pms-primary);
}

.activity-badge {
  display: inline-flex;
  align-items: center;
}

.activity-badge :deep(.el-badge__content.is-fixed) {
  top: 2px;
  right: 4px;
}

.account-item {
  margin-top: 2px;
}

.user-avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--pms-primary), var(--pms-primary));
  color: var(--pms-on-primary);
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

@media (max-width: 900px) {
  .activity-bar {
    flex-basis: 44px;
    width: 44px;
  }

  .activity-item {
    width: 44px;
  }
}
</style>
