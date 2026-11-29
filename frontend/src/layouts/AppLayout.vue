<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="header-top">
        <router-link to="/" class="brand">PMS</router-link>

        <nav class="main-nav">
          <router-link to="/" class="nav-item">{{ t('nav.workspace') }}</router-link>
          <router-link to="/dashboard" class="nav-item">{{ t('nav.dashboard') }}</router-link>
          <router-link to="/notifications" class="nav-item">{{ t('nav.notifications') }}</router-link>
        </nav>

        <div class="header-spacer" />

        <el-button
          v-if="showCreate"
          type="primary"
          :icon="Plus"
          @click="workspace.openCreateProject()"
        >
          {{ t('project.newProject') }}
        </el-button>

        <a
          class="header-icon"
          :href="repoUrl"
          target="_blank"
          rel="noreferrer"
          :title="t('app.github')"
          :aria-label="t('app.github')"
        >
          <svg viewBox="0 0 16 16" width="18" height="18" aria-hidden="true">
            <path
              fill="currentColor"
              d="M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27s1.36.09 2 .27c1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.01 8.01 0 0 0 16 8c0-4.42-3.58-8-8-8z"
            />
          </svg>
        </a>

        <el-tooltip
          :content="updateAvailable
            ? t('app.latestVersion', { version: latestVersion })
            : t('app.currentVersion', { version: appVersion })"
          placement="bottom"
        >
          <a
            v-if="updateAvailable && releaseUrl"
            class="version-badge has-update"
            :href="releaseUrl"
            target="_blank"
            rel="noreferrer"
          >
            v{{ appVersion }}<span class="update-dot" />
          </a>
          <span v-else class="version-badge">v{{ appVersion }}</span>
        </el-tooltip>

        <el-dropdown trigger="click" @command="onLocaleCommand">
          <el-button circle text :title="t('app.language')" :aria-label="t('app.language')">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
              <circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="1.6" />
              <ellipse cx="12" cy="12" rx="4" ry="9" fill="none" stroke="currentColor" stroke-width="1.6" />
              <path d="M3.5 9h17M3.5 15h17" fill="none" stroke="currentColor" stroke-width="1.6" />
            </svg>
          </el-button>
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
          <el-button circle text :title="t('app.theme')" :aria-label="t('app.theme')">
            <el-icon :size="18"><Brush /></el-icon>
          </el-button>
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

        <el-button
          circle
          text
          :title="theme.mode === 'dark' ? t('app.switchToLight') : t('app.switchToDark')"
          :aria-label="theme.mode === 'dark' ? t('app.switchToLight') : t('app.switchToDark')"
          @click="theme.toggleMode()"
        >
          <el-icon :size="18">
            <Sunny v-if="theme.mode === 'dark'" />
            <Moon v-else />
          </el-icon>
        </el-button>

        <el-badge :value="notifications.unreadCount" :max="99" :hidden="notifications.unreadCount === 0">
          <el-button circle text @click="router.push('/notifications')">
            <el-icon :size="18"><Bell /></el-icon>
          </el-button>
        </el-badge>

        <el-dropdown trigger="click" @command="onUserCommand">
          <span class="user-chip">
            <span class="user-avatar">{{ avatarText }}</span>
            <span class="user-name">{{ auth.user?.displayName }}</span>
            <el-icon><ArrowDown /></el-icon>
          </span>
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

      <div v-if="isWorkspace" class="header-filters">
        <el-input
          v-model="workspace.filters.keyword"
          class="filter-search"
          :placeholder="t('workspace.searchPlaceholder')"
          clearable
          :prefix-icon="Search"
        />
        <el-select
          v-model="workspace.filters.typeCode"
          class="filter-select"
          :placeholder="t('workspace.filterType')"
          clearable
        >
          <el-option
            v-for="item in dictionaries.projectTypes"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
        <el-select
          v-model="workspace.filters.status"
          class="filter-select"
          :placeholder="t('workspace.filterStatus')"
          clearable
        >
          <el-option
            v-for="item in PROJECT_STATUS_OPTIONS.filter((s) => s.value !== 'ARCHIVED')"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <span class="filter-label">{{ t('workspace.filterPeriod') }}</span>
        <el-date-picker
          v-model="dateRange"
          class="filter-dates"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="~"
          :start-placeholder="t('workspace.filterStart')"
          :end-placeholder="t('workspace.filterEnd')"
          :clearable="true"
        />
        <el-button
          text
          class="filter-clear"
          :disabled="!hasFilters"
          @click="workspace.resetFilters()"
        >
          {{ t('workspace.clearFilters') }}
        </el-button>
      </div>
    </header>

    <main class="app-main">
      <router-view />
    </main>

    <ProjectFormDialog />
    <MilestoneFormDialog />
    <SubProjectFormDialog />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { ArrowDown, Bell, Brush, Check, Moon, Plus, Search, Sunny } from '@element-plus/icons-vue'
import ProjectFormDialog from '@/components/projects/ProjectFormDialog.vue'
import MilestoneFormDialog from '@/components/milestones/MilestoneFormDialog.vue'
import SubProjectFormDialog from '@/components/projects/SubProjectFormDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { useNotificationStore } from '@/stores/notifications'
import { THEME_OPTIONS, useThemeStore, type ThemeName } from '@/stores/theme'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'
import { systemApi } from '@/api/system'
import { isNewer } from '@/utils/version'
import { GLOBAL_ROLE_LABELS, PROJECT_STATUS_OPTIONS } from '@/constants'

const REPO_URL = 'https://github.com/cyren2019/Project-Management-System'

/** 后台管理入口挂在系统管理员的下拉菜单里，避免顶栏再多一个下拉。 */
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
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()
const notifications = useNotificationStore()
const theme = useThemeStore()

const repoUrl = REPO_URL
const appVersion = __APP_VERSION__
const latestVersion = ref<string | null>(null)
const releaseUrl = ref<string | null>(null)
const updateAvailable = computed(() =>
  !!latestVersion.value && isNewer(latestVersion.value, appVersion))

const isWorkspace = computed(() => route.name === 'workspace')
const showCreate = computed(() =>
  isWorkspace.value && (auth.isGlobalAdmin || workspace.allowUserCreateProject))
const hasFilters = computed(() =>
  !!(workspace.filters.keyword || workspace.filters.typeCode || workspace.filters.status
    || workspace.filters.filterFrom || workspace.filters.filterTo))

const dateRange = computed<string[] | null>({
  get: () => (workspace.filters.filterFrom && workspace.filters.filterTo
    ? [workspace.filters.filterFrom, workspace.filters.filterTo]
    : null),
  set: (value: string[] | null) => {
    workspace.filters.filterFrom = value?.[0] ?? ''
    workspace.filters.filterTo = value?.[1] ?? ''
  }
})

const avatarText = computed(() => (auth.user?.displayName ?? '?').slice(0, 1))
const roleLabel = computed(() =>
  auth.user ? GLOBAL_ROLE_LABELS[auth.user.globalRole] : '')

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

function onLocaleCommand(command: string) {
  setLocale(command as AppLocale)
}

async function checkUpdate() {
  try {
    const release = await systemApi.latestRelease()
    latestVersion.value = release.version
    releaseUrl.value = release.url
  } catch {
    // 版本检查失败不影响使用，静默降级
  }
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

onMounted(() => {
  void dictionaries.load()
  void workspace.loadPublicSettings()
  void notifications.refreshUnread()
  void checkUpdate()
  notifications.startPolling()
})

onBeforeUnmount(() => {
  notifications.stopPolling()
})
</script>

<style scoped lang="scss">
.app-shell {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--pms-bg);
}

.app-header {
  flex: 0 0 auto;
  background: var(--pms-surface);
  border-bottom: 1px solid var(--pms-border);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
  z-index: 20;
}

.header-top {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 16px;
}

.brand {
  font-size: 17px;
  font-weight: 700;
  color: var(--pms-text-strong);
  text-decoration: none;
  letter-spacing: 0.5px;
  white-space: nowrap;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: 12px;
  flex: 0 0 auto;
}

.nav-item {
  padding: 6px 12px;
  border-radius: 6px;
  color: var(--pms-text-secondary);
  text-decoration: none;
  font-size: 14px;
  white-space: nowrap;
}

.nav-item:hover {
  background: var(--pms-fill);
  color: var(--pms-text-strong);
}

.nav-item.router-link-exact-active {
  background: var(--pms-primary-soft);
  color: var(--pms-primary-strong);
  font-weight: 500;
}

.header-spacer {
  flex: 1;
}

.header-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  color: var(--pms-muted);
  transition: background 0.15s ease, color 0.15s ease;
}

.header-icon:hover {
  background: var(--pms-fill);
  color: var(--pms-text-strong);
}

.version-badge {
  font-size: 12px;
  color: var(--pms-muted-light);
  text-decoration: none;
  white-space: nowrap;
  padding: 2px 6px;
  border-radius: 10px;
  position: relative;
}

.version-badge.has-update {
  color: var(--pms-primary);
  background: var(--pms-primary-soft);
  font-weight: 600;
}

.update-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-left: 4px;
  border-radius: 50%;
  background: var(--pms-danger);
  vertical-align: middle;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 999px;
  color: var(--pms-text);
}

.user-chip:hover {
  background: var(--pms-fill);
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

.user-name {
  font-size: 13px;
}

.header-filters {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 16px 8px;
}

.filter-search {
  width: 280px;
  flex: 0 0 280px;
}

.filter-select {
  width: 132px;
  flex: 0 0 132px;
}

.filter-label {
  margin-left: 8px;
  font-size: 12px;
  color: var(--pms-muted);
  white-space: nowrap;
}

/* 日期选择器根节点拿不到 scoped 属性，且自带 el-input__wrapper 的 flex-grow。 */
.header-filters :deep(.filter-dates) {
  width: 240px;
  flex: 0 0 240px;
}

.filter-clear {
  margin-left: 4px;
}

.app-main {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

@media (max-width: 1100px) {
  .header-top {
    gap: 8px;
    padding: 0 12px;
  }

  .brand {
    font-size: 15px;
  }

  .main-nav {
    margin-left: 4px;
  }

  .nav-item {
    padding: 6px 8px;
    font-size: 13px;
  }

  .header-filters {
    flex-wrap: wrap;
    padding: 0 12px 8px;
  }

  .filter-search {
    width: 220px;
    flex: 0 0 220px;
  }

  .header-filters :deep(.filter-dates) {
    width: 220px;
    flex: 0 0 220px;
  }
}
</style>
