<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="header-top">
        <router-link to="/" class="brand">DT 项目管理系统</router-link>

        <nav class="main-nav">
          <router-link to="/" class="nav-item">工作台</router-link>
          <router-link to="/dashboard" class="nav-item">统计看板</router-link>
          <router-link to="/notifications" class="nav-item">通知</router-link>
        </nav>

        <div class="header-spacer" />

        <el-button
          v-if="showCreate"
          type="primary"
          :icon="Plus"
          @click="workspace.openCreateProject()"
        >
          新建项目
        </el-button>

        <el-dropdown v-if="auth.isSysAdmin" trigger="click" @command="onAdminCommand">
          <el-button text>
            后台管理
            <el-icon class="el-icon--right"><ArrowDown /></el-icon>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="users">用户管理</el-dropdown-item>
              <el-dropdown-item command="dictionaries">字典管理</el-dropdown-item>
              <el-dropdown-item command="templates">模板与字段</el-dropdown-item>
              <el-dropdown-item command="settings">系统参数</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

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
              <el-dropdown-item divided command="password">修改密码</el-dropdown-item>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>

      <div v-if="isWorkspace" class="header-filters">
        <el-input
          v-model="workspace.filters.keyword"
          class="filter-search"
          placeholder="搜索项目（任意字段值）"
          clearable
          :prefix-icon="Search"
        />
        <el-select
          v-model="workspace.filters.typeCode"
          class="filter-select"
          placeholder="项目类型"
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
          placeholder="项目状态"
          clearable
        >
          <el-option
            v-for="item in PROJECT_STATUS_OPTIONS.filter((s) => s.value !== 'ARCHIVED')"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          class="filter-dates"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="筛选开始"
          end-placeholder="筛选结束"
          :clearable="true"
        />
        <el-button text :disabled="!hasFilters" @click="workspace.resetFilters()">清空筛选</el-button>
      </div>
    </header>

    <main class="app-main">
      <router-view />
    </main>

    <ProjectFormDialog />
    <MilestoneFormDialog />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, Bell, Plus, Search } from '@element-plus/icons-vue'
import ProjectFormDialog from '@/components/projects/ProjectFormDialog.vue'
import MilestoneFormDialog from '@/components/milestones/MilestoneFormDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { useNotificationStore } from '@/stores/notifications'
import { GLOBAL_ROLE_LABELS, PROJECT_STATUS_OPTIONS } from '@/constants'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()
const notifications = useNotificationStore()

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

function onAdminCommand(command: string) {
  void router.push(`/admin/${command}`)
}

async function onUserCommand(command: string) {
  if (command === 'password') {
    void router.push('/change-password')
    return
  }
  if (command === 'logout') {
    try {
      await auth.logout()
    } catch {
      ElMessage.warning('退出登录请求失败，本地会话已清除')
    }
    notifications.stopPolling()
    void router.push('/login')
  }
}

onMounted(() => {
  void dictionaries.load()
  void workspace.loadPublicSettings()
  void notifications.refreshUnread()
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
  background: #fff;
  border-bottom: 1px solid var(--pms-border);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
  z-index: 20;
}

.header-top {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 20px;
}

.brand {
  font-size: 17px;
  font-weight: 700;
  color: #111827;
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
  color: #4b5563;
  text-decoration: none;
  font-size: 14px;
  white-space: nowrap;
}

.nav-item:hover {
  background: #f3f4f6;
  color: #111827;
}

.nav-item.router-link-exact-active {
  background: #eef2ff;
  color: #4338ca;
  font-weight: 600;
}

.header-spacer {
  flex: 1;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 999px;
  color: #374151;
}

.user-chip:hover {
  background: #f3f4f6;
}

.user-avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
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
  gap: 10px;
  padding: 0 20px 10px;
}

.filter-search {
  width: 320px;
}

.filter-select {
  width: 150px;
}

.filter-dates {
  width: 260px;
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
    padding: 0 12px 10px;
  }

  .filter-search {
    width: 240px;
  }
}
</style>
