<template>
  <div class="project-list">
    <div class="panel-head">
      <div class="panel-title">
        {{ t('project.listTitle') }}
        <span class="count">{{ total }}</span>
      </div>
      <span class="panel-hint">{{ t('project.listHint') }}</span>
    </div>

    <el-scrollbar class="panel-scroll" v-loading="loading">
      <div v-if="!projects.length && !loading" class="panel-empty">
        <el-empty :description="t('project.empty')" :image-size="72" />
      </div>

      <div v-for="group in groups" :key="group.key" class="folder-group">
        <button
          v-if="groups.length > 1"
          class="folder-head"
          type="button"
          @click="toggle(group.key)"
        >
          <el-icon class="folder-caret" :class="{ collapsed: isCollapsed(group.key) }">
            <ArrowDown />
          </el-icon>
          <span class="folder-name">{{ group.label }}</span>
          <span class="folder-count">{{ group.projects.length }}</span>
        </button>

        <template v-if="!isCollapsed(group.key)">
          <div
            v-for="project in group.projects"
            :key="project.id"
            class="project-item"
            :class="{ selected: project.id === selectedId }"
            @click="$emit('select', project.id)"
            @dblclick="$emit('open-detail', project.id)"
          >
            <div class="item-top">
              <span
                class="type-chip"
                :style="{ background: project.type.color || 'var(--pms-muted)' }"
              />
              <span class="project-name" :title="project.name">{{ project.name }}</span>
              <el-button
                class="detail-btn"
                text
                size="small"
                @click.stop="$emit('open-detail', project.id)"
              >
                {{ t('project.detail') }}
              </el-button>
            </div>

            <div class="item-meta">
              <el-tag size="small" :type="PROJECT_STATUS_TAG[project.status]" effect="light">
                {{ t(`labels.projectStatus.${project.status}`) }}
              </el-tag>
              <span class="type-label">{{ project.type.label }}</span>
              <el-tag
                v-if="project.visibility === 'PRIVATE'"
                size="small"
                type="info"
                effect="plain"
              >
                {{ t('project.private') }}
              </el-tag>
            </div>

            <div v-if="project.tags?.length" class="item-tags">
              <span v-for="tag in project.tags" :key="tag" class="tag-chip">{{ tag }}</span>
            </div>

            <div class="item-dates" :class="{ overdue: project.overdue }">
              {{ project.startDate }} ~ {{ project.plannedEndDate }}
              <span v-if="project.overdue" class="overdue-label">{{ t('project.overdue') }}</span>
            </div>

            <div class="item-progress">
              <el-progress
                :percentage="project.progress ?? 0"
                :stroke-width="6"
                :show-text="false"
                :color="progressColor(project.progress ?? 0)"
              />
              <span class="progress-text">
                {{ project.milestoneDone }}/{{ project.milestoneTotal }} ·
                {{ project.progress ?? 0 }}%
              </span>
            </div>
          </div>
        </template>
      </div>

      <div v-if="hasMore" class="load-more">
        <el-button text size="small" :disabled="loading" @click="$emit('load-more')">
          {{ t('project.loadMore', { shown: projects.length, total }) }}
        </el-button>
      </div>
    </el-scrollbar>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ArrowDown } from '@element-plus/icons-vue'
import type { ProjectFolder, ProjectListItem } from '@/types'
import { PROJECT_STATUS_TAG } from '@/constants'

const UNGROUPED = '__ungrouped__'

const props = defineProps<{
  projects: ProjectListItem[]
  folders: ProjectFolder[]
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

const { t } = useI18n()
const collapsed = ref<Set<string>>(new Set())

interface Group {
  key: string
  label: string
  projects: ProjectListItem[]
}

/** 按目录分组：顺序取目录本身的顺序，未分组始终排在最后。 */
const groups = computed<Group[]>(() => {
  const byFolder = new Map<string, ProjectListItem[]>()
  for (const project of props.projects) {
    const key = project.folder ? String(project.folder.id) : UNGROUPED
    const bucket = byFolder.get(key)
    if (bucket) {
      bucket.push(project)
    } else {
      byFolder.set(key, [project])
    }
  }

  const result: Group[] = []
  for (const folder of props.folders) {
    const items = byFolder.get(String(folder.id))
    if (items?.length) {
      result.push({ key: String(folder.id), label: folder.name, projects: items })
    }
  }
  const ungrouped = byFolder.get(UNGROUPED)
  if (ungrouped?.length) {
    result.push({ key: UNGROUPED, label: t('project.ungrouped'), projects: ungrouped })
  }
  return result
})

function toggle(key: string) {
  const next = new Set(collapsed.value)
  if (next.has(key)) {
    next.delete(key)
  } else {
    next.add(key)
  }
  collapsed.value = next
}

function isCollapsed(key: string) {
  return collapsed.value.has(key)
}

function progressColor(progress: number): string {
  if (progress >= 100) {
    return 'var(--pms-success)'
  }
  if (progress >= 60) {
    return 'var(--pms-primary)'
  }
  return 'var(--pms-warning)'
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
  color: var(--pms-text-strong);
  display: flex;
  align-items: center;
  gap: 8px;
}

.count {
  font-size: 12px;
  color: var(--pms-muted);
  background: var(--pms-fill);
  border-radius: 10px;
  padding: 0 8px;
}

.panel-hint {
  font-size: 12px;
  color: var(--pms-muted-light);
}

.panel-scroll {
  flex: 1;
  min-height: 0;
}

.panel-empty {
  padding: 24px 8px;
}

.folder-head {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 8px 14px 6px;
  border: none;
  border-top: 1px solid var(--pms-line-soft);
  background: var(--pms-fill-soft);
  color: var(--pms-text-secondary);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  text-align: left;
}

.folder-head:hover {
  background: var(--pms-fill);
}

.folder-caret {
  transition: transform 0.15s ease;
}

.folder-caret.collapsed {
  transform: rotate(-90deg);
}

.folder-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.folder-count {
  color: var(--pms-muted-light);
  font-weight: 500;
}

.project-item {
  padding: 12px 14px;
  border-bottom: 1px solid var(--pms-line-soft);
  cursor: pointer;
  transition: background 0.15s ease;
}

.project-item:hover {
  background: var(--pms-surface-2);
}

.project-item.selected {
  background: var(--pms-primary-soft);
  box-shadow: inset 3px 0 0 var(--pms-primary);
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
  color: var(--pms-text-strong);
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
  color: var(--pms-muted);
}

.item-tags {
  display: flex;
  gap: 4px;
  margin-top: 6px;
  flex-wrap: wrap;
}

.tag-chip {
  font-size: 11px;
  line-height: 1.6;
  padding: 0 6px;
  border-radius: 8px;
  color: var(--pms-primary-strong);
  background: var(--pms-primary-soft);
}

.item-dates {
  margin-top: 6px;
  font-size: 12px;
  color: var(--pms-muted);
}

.item-dates.overdue {
  color: var(--pms-danger);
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
  color: var(--pms-muted);
  white-space: nowrap;
}

.load-more {
  padding: 12px 8px 16px;
  text-align: center;
}
</style>
