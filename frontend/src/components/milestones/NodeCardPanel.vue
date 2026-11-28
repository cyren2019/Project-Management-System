<template>
  <div class="node-panel" v-loading="loading">
    <div class="np-head">
      <div class="np-title">
        节点卡片
        <span class="np-project">{{ projectName }}</span>
      </div>
      <div class="np-filter">
        <span class="np-label">重要性 >= {{ threshold }}</span>
        <el-slider
          :model-value="threshold"
          :min="1"
          :max="5"
          :step="1"
          :show-tooltip="false"
          class="np-slider"
          @update:model-value="onThreshold"
        />
        <span class="np-count">显示 {{ shown }} / 共 {{ total }} 个节点</span>
      </div>
    </div>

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
          <span v-if="milestone.overdue" class="overdue">逾期</span>
        </div>
        <div class="card-owner">
          {{ milestone.owner?.displayName || '未指定负责人' }}
          <span class="importance">重要性 {{ milestone.importance }}</span>
        </div>
      </div>
    </div>

    <el-empty v-else description="当前重要性阈值下没有节点" :image-size="42" />
  </div>
</template>

<script setup lang="ts">
import type { MilestoneSummary } from '@/types'
import { MILESTONE_STATUS_LABELS, MILESTONE_STATUS_TAG } from '@/constants'

defineProps<{
  projectName: string
  milestones: MilestoneSummary[]
  total: number
  shown: number
  threshold: number
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'update:threshold', value: number): void
  (e: 'select', id: number): void
}>()

function onThreshold(value: number | number[]) {
  const next = Array.isArray(value) ? value[0] : value
  emit('update:threshold', next)
}
</script>

<style scoped lang="scss">
.node-panel {
  position: absolute;
  left: 300px;
  right: 0;
  bottom: 0;
  height: 148px;
  background: var(--pms-surface);
  border-top: 1px solid var(--pms-border);
  box-shadow: 0 -6px 20px rgba(15, 23, 42, 0.08);
  z-index: 15;
  display: flex;
  flex-direction: column;
}

.np-head {
  height: 44px;
  flex: 0 0 44px;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 16px;
  border-bottom: 1px solid var(--pms-line-soft);
}

.np-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text-strong);
  white-space: nowrap;
}

.np-project {
  margin-left: 8px;
  font-weight: 400;
  color: var(--pms-muted);
  max-width: 260px;
  display: inline-block;
  overflow: hidden;
  text-overflow: ellipsis;
  vertical-align: bottom;
}

.np-filter {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}

.np-label {
  font-size: 12px;
  color: var(--pms-text-secondary);
  white-space: nowrap;
}

.np-slider {
  width: 150px;
}

.np-count {
  font-size: 12px;
  color: var(--pms-muted);
  white-space: nowrap;
}

.np-cards {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding: 10px 16px;
}

.node-card {
  flex: 0 0 220px;
  border: 1px solid var(--pms-border);
  border-top: 3px solid var(--pms-muted);
  border-radius: 8px;
  padding: 8px 10px;
  background: var(--pms-surface);
  cursor: pointer;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.node-card:hover {
  box-shadow: 0 6px 16px rgba(15, 23, 42, 0.12);
  transform: translateY(-1px);
}

.node-card.overdue {
  border-color: var(--pms-danger-soft-border);
  background: var(--pms-surface)7f7;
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

.overdue {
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
