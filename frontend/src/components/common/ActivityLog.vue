<template>
  <div class="activity-log">
    <div v-if="items.length" class="activity-list">
      <div v-for="item in items" :key="item.id" class="activity-row">
        <el-tag size="small" effect="plain" :type="tagType(item.action)">
          {{ ACTIVITY_ACTION_LABELS[item.action] || item.action }}
        </el-tag>
        <span v-if="showProject" class="activity-project">{{ projectName(item) }}</span>
        <span class="activity-summary">{{ item.summary }}</span>
        <span class="activity-meta">
          {{ item.actor?.displayName || '系统' }} · {{ formatDateTime(item.createdAt) }}
        </span>
      </div>
    </div>
    <el-empty v-else :description="emptyText" :image-size="42" />
  </div>
</template>

<script setup lang="ts">
import { ACTIVITY_ACTION_LABELS } from '@/constants'
import type { DashboardActivity, ProjectActivity } from '@/types'

defineProps<{
  items: (ProjectActivity | DashboardActivity)[]
  showProject?: boolean
  emptyText?: string
}>()

function tagType(action: string): 'warning' | 'info' {
  return action === 'PROJECT_OWNER_CHANGED' || action.startsWith('PROJECT_TRANSFER_')
    ? 'warning'
    : 'info'
}

function projectName(item: ProjectActivity | DashboardActivity): string {
  return (item as DashboardActivity).projectName ?? ''
}

function formatDateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}
</script>

<style scoped lang="scss">
.activity-list {
  display: flex;
  flex-direction: column;
}

.activity-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 2px;
  border-bottom: 1px solid var(--pms-fill);
  font-size: 12px;
  min-width: 0;
}

.activity-row:last-child {
  border-bottom: none;
}

.activity-project {
  flex: 0 0 auto;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--pms-text-strong);
  font-weight: 500;
}

.activity-summary {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--pms-text-secondary);
}

.activity-meta {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--pms-muted-light);
  white-space: nowrap;
}
</style>
