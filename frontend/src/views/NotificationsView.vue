<template>
  <div class="page" v-loading="store.loading">
    <div class="page-head">
      <div>
        <div class="page-title">通知中心</div>
        <div class="page-sub">项目成员变更、转让申请、节点指派与到期提醒</div>
      </div>
      <div class="head-actions">
        <el-switch
          v-model="store.unreadOnly"
          active-text="仅看未读"
          @change="resetAndLoad"
        />
        <el-button :disabled="store.unreadCount === 0" @click="markAll">全部已读</el-button>
        <el-button :icon="Refresh" @click="reload">刷新</el-button>
      </div>
    </div>

    <div class="notice-list">
      <div
        v-for="item in store.items"
        :key="item.id"
        class="notice-card"
        :class="{ unread: !item.readAt, disabled: item.milestoneDeleted }"
        @click="open(item)"
      >
        <div class="notice-icon" :class="item.type.toLowerCase()">
          <el-icon>
            <Bell v-if="item.type === 'MILESTONE_DUE_SOON' || item.type === 'MILESTONE_OVERDUE'" />
            <UserFilled v-else-if="item.type === 'PROJECT_MEMBER_ADDED'" />
            <Switch v-else-if="item.type.startsWith('PROJECT_TRANSFER_')" />
            <Flag v-else />
          </el-icon>
        </div>
        <div class="notice-main">
          <div class="notice-title">
            {{ item.title }}
            <el-tag size="small" effect="plain" type="info">
              {{ NOTIFICATION_TYPE_LABELS[item.type] }}
            </el-tag>
            <el-tag v-if="item.milestoneDeleted" size="small" type="warning" effect="plain">
              节点已删除
            </el-tag>
            <span v-if="!item.readAt" class="unread-dot" />
          </div>
          <div class="notice-body">{{ item.body }}</div>
          <div class="notice-time">{{ formatDateTime(item.createdAt) }}</div>
        </div>
        <div class="notice-side">
          <template v-if="item.type === 'PROJECT_TRANSFER_REQUESTED' && item.transferRequestId">
            <el-button
              type="primary"
              size="small"
              @click.stop="acceptTransfer(item)"
            >
              同意
            </el-button>
            <el-button size="small" @click.stop="rejectTransfer(item)">拒绝</el-button>
          </template>
          <el-button
            v-else-if="!item.readAt"
            text
            size="small"
            @click.stop="markRead(item.id)"
          >
            标记已读
          </el-button>
        </div>
      </div>

      <el-empty v-if="!store.items.length && !store.loading" description="暂无通知" />
    </div>

    <div v-if="store.total > pageSize" class="pager">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="store.total"
        layout="prev, pager, next"
        @current-change="loadPage"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, Flag, Refresh, Switch, UserFilled } from '@element-plus/icons-vue'
import { useNotificationStore } from '@/stores/notifications'
import { transferApi } from '@/api/transfers'
import { ApiError, errorMessage } from '@/api/http'
import { NOTIFICATION_TYPE_LABELS } from '@/constants'
import type { NotificationItem } from '@/types'

const router = useRouter()
const store = useNotificationStore()

const page = ref(1)
const pageSize = 20

async function reload() {
  page.value = 1
  try {
    await store.load(1, pageSize)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function loadPage(next: number) {
  page.value = next
  try {
    await store.load(next, pageSize)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function resetAndLoad() {
  void reload()
}

async function markAll() {
  try {
    await store.markAllRead()
    ElMessage.success('已全部标记为已读')
    await store.load(page.value, pageSize)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function markRead(id: number) {
  try {
    await store.markRead(id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function passwordErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code === 'PASSWORD_MISMATCH') {
    return '密码错误，请重试'
  }
  if (error instanceof ApiError && error.code === 'PASSWORD_CONFIRM_LOCKED') {
    return error.message
  }
  return errorMessage(error)
}

async function acceptTransfer(item: NotificationItem) {
  if (!item.transferRequestId) {
    return
  }
  const confirmed = await ElMessageBox.prompt(
    '接受后将立即成为项目负责人，请输入当前账号密码确认。',
    '接受项目转让',
    {
      inputType: 'password',
      inputPlaceholder: '当前账号密码',
      inputValidator: (value: string) => (value ? true : '请输入密码')
    }
  ).catch(() => null)
  if (!confirmed) {
    return
  }
  try {
    const result = await transferApi.accept(item.transferRequestId, confirmed.value)
    await store.markRead(item.id).catch(() => undefined)
    if (result.status === 'ACCEPTED') {
      ElMessage.success('已接受转让，你已成为项目负责人')
      await reload()
      if (item.projectId != null) {
        await router.push({ path: '/', query: { project: String(item.projectId) } })
      }
    } else {
      ElMessage.warning('转让申请已失效，请联系项目负责人重新发起')
      await reload()
    }
  } catch (error) {
    ElMessage.error(passwordErrorMessage(error))
  }
}

async function rejectTransfer(item: NotificationItem) {
  if (!item.transferRequestId) {
    return
  }
  try {
    await ElMessageBox.confirm('确认拒绝该转让申请？发起人会收到通知。', '拒绝转让', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await transferApi.reject(item.transferRequestId)
    await store.markRead(item.id).catch(() => undefined)
    ElMessage.success('已拒绝转让申请')
    await reload()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function open(item: NotificationItem) {
  if (item.milestoneDeleted) {
    ElMessage.warning('该通知指向的节点已被删除')
    return
  }
  if (!item.readAt) {
    await markRead(item.id)
  }
  if (item.milestoneId) {
    const query: Record<string, string> = { milestone: String(item.milestoneId) }
    if (item.projectId != null) {
      query.project = String(item.projectId)
    }
    await router.push({ path: '/', query })
    return
  }
  if (item.projectId != null) {
    await router.push({ path: '/', query: { project: String(item.projectId) } })
  }
}

function formatDateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

onMounted(reload)
</script>

<style scoped lang="scss">
.page {
  height: 100%;
  overflow: auto;
  padding: 20px 24px 32px;
  background: var(--pms-bg);
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 18px;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

.page-sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--pms-muted);
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.notice-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.notice-card {
  display: flex;
  gap: 12px;
  background: var(--pms-surface);
  border-radius: 10px;
  padding: 14px 16px;
  border: 1px solid var(--pms-line-soft);
  cursor: pointer;
  transition: box-shadow 0.15s ease;
}

.notice-card:hover {
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.08);
}

.notice-card.unread {
  border-left: 3px solid var(--pms-primary);
}

.notice-card.disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

.notice-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  flex: 0 0 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--pms-primary-soft);
  color: var(--pms-primary-strong);
}

.notice-icon.milestone_overdue {
  background: var(--pms-danger-soft);
  color: var(--pms-danger);
}

.notice-icon.milestone_due_soon {
  background: var(--pms-surface)beb;
  color: var(--pms-warning);
}

.notice-main {
  flex: 1;
  min-width: 0;
}

.notice-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--pms-text-strong);
}

.unread-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--pms-primary);
}

.notice-body {
  margin-top: 4px;
  font-size: 13px;
  color: var(--pms-text-secondary);
  line-height: 1.6;
}

.notice-time {
  margin-top: 6px;
  font-size: 11px;
  color: var(--pms-muted-light);
}

.notice-side {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 6px;
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
