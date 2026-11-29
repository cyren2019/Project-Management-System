<template>
  <div class="node-panel" :class="{ collapsed }" v-loading="loading">
    <button
      type="button"
      class="np-head"
      :aria-expanded="!collapsed"
      @click="$emit('toggle')"
    >
      <el-icon class="np-caret" :class="{ collapsed }"><ArrowDown /></el-icon>
      <span class="np-title">节点卡片</span>
      <span class="np-project">{{ projectName }}</span>
      <span class="np-count">显示 {{ shown }} / 共 {{ total }} 个节点</span>
      <span class="np-hint">{{ collapsed ? '展开' : '收起' }}</span>
    </button>

    <div v-show="!collapsed" class="np-body">
      <div v-if="milestones.length" class="np-cards">
        <div
          v-for="milestone in milestones"
          :key="milestone.id"
          class="node-card"
          :class="{ overdue: milestone.overdue, done: milestone.status === 'DONE' }"
          :style="{ borderTopColor: milestone.type.color || 'var(--pms-muted)' }"
          @click="$emit('select', milestone.id)"
        >
          <div class="card-head">
            <span class="card-name" :title="milestone.name">{{ milestone.name }}</span>
            <el-tag size="small" :type="MILESTONE_STATUS_TAG[milestone.status]" effect="plain">
              {{ MILESTONE_STATUS_LABELS[milestone.status] }}
            </el-tag>
          </div>
          <div class="card-meta">
            <span>{{ milestone.type.label }}</span>
            <span>{{ milestone.plannedDate }}</span>
            <span v-if="milestone.overdue" class="overdue-text">逾期</span>
          </div>
          <div class="card-owner">
            {{ milestone.owner?.displayName || '未指定负责人' }}
            <span class="importance">重要性 {{ milestone.importance }}</span>
          </div>
        </div>
      </div>

      <el-empty v-else description="当前重要性阈值下没有节点" :image-size="42" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ArrowDown } from '@element-plus/icons-vue'
import type { MilestoneSummary } from '@/types'
import { MILESTONE_STATUS_LABELS, MILESTONE_STATUS_TAG } from '@/constants'

defineProps<{
  projectName: string
  milestones: MilestoneSummary[]
  total: number
  shown: number
  loading: boolean
  collapsed: boolean
}>()

defineEmits<{
  (e: 'toggle'): void
  (e: 'select', id: number): void
}>()
</script>

<style scoped lang="scss">
.node-panel {
  flex: 0 0 auto;
  height: 34px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--pms-surface);
  border-top: 1px solid var(--pms-border);
  transition: height 0.18s ease;
}

.node-panel:not(.collapsed) {
  height: 152px;
}

.np-head {
  flex: 0 0 34px;
  height: 34px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  border: none;
  background: transparent;
  color: var(--pms-text-secondary);
  cursor: pointer;
  text-align: left;
  font: inherit;
}

.np-head:hover {
  background: var(--pms-fill-soft);
}

.np-caret {
  color: var(--pms-muted);
  transition: transform 0.15s ease;
}

.np-caret.collapsed {
  transform: rotate(-90deg);
}

.np-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text-strong);
  white-space: nowrap;
}

.np-project {
  font-size: 12px;
  color: var(--pms-muted);
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.np-count {
  font-size: 12px;
  color: var(--pms-muted);
  white-space: nowrap;
}

.np-hint {
  margin-left: auto;
  font-size: 12px;
  color: var(--pms-muted-light);
  white-space: nowrap;
}

.np-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.np-cards {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding: 10px 14px;
}

.node-card {
  flex: 0 0 208px;
  border: 1px solid var(--pms-border);
  border-top: 3px solid var(--pms-muted);
  border-radius: 8px;
  padding: 8px 10px;
  background: var(--pms-surface);
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.node-card:hover {
  border-color: var(--pms-primary);
  background: var(--pms-fill-soft);
}

.node-card.overdue {
  border-color: var(--pms-danger-soft-border);
}

.node-card.done {
  opacity: 0.75;
}

.card-head {
  display: flex;
  align-items: center;
  gap: 6px;
}

.card-name {
  flex: 1;
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text-strong);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-meta {
  margin-top: 5px;
  display: flex;
  gap: 8px;
  font-size: 11px;
  color: var(--pms-muted);
}

.overdue-text {
  color: var(--pms-danger);
  font-weight: 600;
}

.card-owner {
  margin-top: 4px;
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--pms-muted-light);
}

.importance {
  color: var(--pms-primary);
}
</style>
