<template>
  <div class="project-list">
    <div class="panel-head">
      <div class="panel-title">
        项目列表
        <span class="count">{{ total }}</span>
      </div>
      <span class="panel-hint">点击选中，详情查看</span>
    </div>

    <el-scrollbar class="panel-scroll" v-loading="loading">
      <div v-if="!projects.length && !loading" class="panel-empty">
        <el-empty description="没有符合条件的项目" :image-size="72" />
      </div>

      <div
        v-for="project in projects"
        :key="project.id"
        class="project-item"
        :class="{ selected: project.id === selectedId }"
        @click="$emit('select', project.id)"
        @dblclick="$emit('open-detail', project.id)"
      >
        <div class="item-top">
          <span class="type-chip" :style="{ background: project.type.color || '#6b7280' }" />
          <span class="project-name" :title="project.name">{{ project.name }}</span>
          <el-button
            class="detail-btn"
            text
            size="small"
            @click.stop="$emit('open-detail', project.id)"
          >
            详情
          </el-button>
        </div>

        <div class="item-meta">
          <el-tag size="small" :type="PROJECT_STATUS_TAG[project.status]" effect="light">
            {{ PROJECT_STATUS_LABELS[project.status] }}
          </el-tag>
          <span class="type-label">{{ project.type.label }}</span>
          <el-tag v-if="project.visibility === 'PRIVATE'" size="small" type="info" effect="plain">
            私有
          </el-tag>
        </div>

        <div class="item-dates" :class="{ overdue: project.overdue }">
          {{ project.startDate }} ~ {{ project.plannedEndDate }}
          <span v-if="project.overdue" class="overdue-label">逾期</span>
        </div>

        <div class="item-progress">
          <el-progress
            :percentage="project.progress ?? 0"
            :stroke-width="6"
            :show-text="false"
            :color="progressColor(project.progress ?? 0)"
          />
          <span class="progress-text">
            {{ project.milestoneDone }}/{{ project.milestoneTotal }} · {{ project.progress ?? 0 }}%
          </span>
        </div>
      </div>

      <div v-if="hasMore" class="load-more">
        <el-button text size="small" :disabled="loading" @click="$emit('load-more')">
          加载更多（已显示 {{ projects.length }} / 共 {{ total }}）
        </el-button>
      </div>
    </el-scrollbar>
  </div>
</template>

<script setup lang="ts">
import type { ProjectListItem } from '@/types'
import {
  PROJECT_STATUS_LABELS,
  PROJECT_STATUS_TAG
} from '@/constants'

defineProps<{
  projects: ProjectListItem[]
  total: number
  loading: boolean
  hasMore: boolean
  selectedId: number | null
}>()

defineEmits<{
  (e: 'select', id: number): void
  (e: 'open-detail', id: number): void
  (e: 'load-more'): void
}>()

function progressColor(progress: number): string {
  if (progress >= 100) {
    return '#10b981'
  }
  if (progress >= 60) {
    return '#6366f1'
  }
  return '#f59e0b'
}
</script>

<style scoped lang="scss">
.project-list {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.panel-head {
  padding: 14px 16px 10px;
  border-bottom: 1px solid var(--pms-border);
}

.panel-title {
  font-size: 14px;
  font-weight: 600;
  color: #111827;
  display: flex;
  align-items: center;
  gap: 8px;
}

.count {
  font-size: 12px;
  color: #6b7280;
  background: #f3f4f6;
  border-radius: 10px;
  padding: 0 8px;
}

.panel-hint {
  font-size: 12px;
  color: #9ca3af;
}

.panel-scroll {
  flex: 1;
  min-height: 0;
}

.panel-empty {
  padding: 24px 8px;
}

.load-more {
  padding: 12px 8px 16px;
  text-align: center;
}

.project-item {
  padding: 12px 14px;
  border-bottom: 1px solid #f1f3f7;
  cursor: pointer;
  transition: background 0.15s ease;
}

.project-item:hover {
  background: #f8fafc;
}

.project-item.selected {
  background: #eef2ff;
  box-shadow: inset 3px 0 0 #6366f1;
}

.item-top {
  display: flex;
  align-items: center;
  gap: 8px;
}

.type-chip {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: 0 0 8px;
}

.project-name {
  font-size: 13px;
  font-weight: 600;
  color: #111827;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
}

.detail-btn {
  opacity: 0;
  transition: opacity 0.15s ease;
}

.project-item:hover .detail-btn {
  opacity: 1;
}

.item-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  flex-wrap: wrap;
}

.type-label {
  font-size: 12px;
  color: #6b7280;
}

.item-dates {
  margin-top: 6px;
  font-size: 12px;
  color: #6b7280;
}

.item-dates.overdue {
  color: #dc2626;
}

.overdue-label {
  margin-left: 6px;
  font-weight: 600;
}

.item-progress {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.item-progress :deep(.el-progress) {
  flex: 1;
}

.progress-text {
  font-size: 11px;
  color: #6b7280;
  white-space: nowrap;
}
</style>
