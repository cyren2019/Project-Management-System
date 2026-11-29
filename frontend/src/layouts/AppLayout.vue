<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="header-top">
        <router-link to="/" class="brand">
          <img src="/logo-blue.svg" alt="" class="brand-logo" />
          <span>PMS</span>
        </router-link>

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
      </div>
    </header>

    <main class="app-main">
      <AppActivityBar />
      <div class="route-view">
        <router-view />
      </div>
    </main>

    <ProjectFormDialog />
    <MilestoneFormDialog />
    <SubProjectFormDialog />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Plus } from '@element-plus/icons-vue'
import AppActivityBar from './AppActivityBar.vue'
import ProjectFormDialog from '@/components/projects/ProjectFormDialog.vue'
import MilestoneFormDialog from '@/components/milestones/MilestoneFormDialog.vue'
import SubProjectFormDialog from '@/components/projects/SubProjectFormDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { useNotificationStore } from '@/stores/notifications'
import { systemApi } from '@/api/system'
import { isNewer } from '@/utils/version'
import pkgVersion from 'virtual:pms-version'

const REPO_URL = 'https://github.com/cyren2019/Project-Management-System'

const { t } = useI18n()

const route = useRoute()
const auth = useAuthStore()
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()
const notifications = useNotificationStore()

const repoUrl = REPO_URL
const appVersion = pkgVersion
const latestVersion = ref<string | null>(null)
const releaseUrl = ref<string | null>(null)
const updateAvailable = computed(() =>
  !!latestVersion.value && isNewer(latestVersion.value, appVersion))

const isWorkspace = computed(() => route.name === 'workspace')
const showCreate = computed(() =>
  isWorkspace.value && (auth.isGlobalAdmin || workspace.allowUserCreateProject))

async function checkUpdate() {
  try {
    const release = await systemApi.latestRelease()
    latestVersion.value = release.version
    releaseUrl.value = release.url
  } catch {
    // 版本检查失败不影响使用，静默降级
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
  height: 48px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 16px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 17px;
  font-weight: 700;
  color: var(--pms-text-strong);
  text-decoration: none;
  letter-spacing: 0.5px;
  white-space: nowrap;
}

.brand-logo {
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  display: block;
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

.app-main {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: row;
  overflow: hidden;
}

.route-view {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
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

  .brand-logo {
    width: 30px;
    height: 30px;
    flex-basis: 30px;
  }
}
</style>
