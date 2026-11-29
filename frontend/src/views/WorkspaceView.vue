<template>
  <div class="workspace">
    <ProjectFilterBar />

    <div v-if="workspace.truncated" class="truncate-bar">
      <el-icon><Warning /></el-icon>
      <span>结果过多，已截断显示。请缩小筛选条件或时间范围以查看更多内容。</span>
    </div>

    <TimelineView
      :rows="boardRows"
      :view-from="workspace.viewFrom"
      :view-to="workspace.viewTo"
      :px-per-day="workspace.pxPerDay"
      :selected-project-id="workspace.selectedProjectId"
      :selected-milestone-id="workspace.selectedMilestoneId"
      :importance-threshold="workspace.importanceThreshold"
      :node-cards-visible="workspace.nodeCardsVisible"
      :loading="workspace.timelineLoading || workspace.projectsLoading"
      @select-project="onSelectProject"
      @open-project="onOpenProject"
      @toggle-project="onToggleProject"
      @create-subproject="workspace.openCreateSubProject"
      @edit-subproject="onEditSubProject"
      @select-milestone="onSelectMilestone"
      @reset-view="workspace.resetView()"
      @center-today="workspace.centerOnToday()"
      @zoom="onZoom"
      @update:importance="onThresholdChange"
      @load-more="workspace.loadMoreProjects"
      @toggle-node-cards="workspace.toggleNodeCards"
    />

    <NodeCardPanel
      v-if="workspace.selectedProjectId != null"
      :project-name="workspace.selectedProjectName"
      :milestones="workspace.importanceFilteredMilestones"
      :total="workspace.nodeCounts.total"
      :shown="workspace.nodeCounts.shown"
      :loading="workspace.projectMilestonesLoading"
      :collapsed="!workspace.nodeCardsVisible"
      @toggle="workspace.toggleNodeCards"
      @select="onSelectMilestoneFromCard"
    />

    <ProjectDrawer v-if="workspace.drawer === 'project'" />
    <MilestoneDrawer v-if="workspace.drawer === 'milestone'" />
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute, useRouter, type LocationQuery } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Warning } from '@element-plus/icons-vue'
import TimelineView from '@/components/timeline/TimelineView.vue'
import NodeCardPanel from '@/components/milestones/NodeCardPanel.vue'
import ProjectDrawer from '@/components/projects/ProjectDrawer.vue'
import ProjectFilterBar from '@/components/projects/ProjectFilterBar.vue'
import MilestoneDrawer from '@/components/milestones/MilestoneDrawer.vue'
import { buildBoardRows } from '@/components/timeline/boardRows'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import type { TimelineSubProject } from '@/types'

const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

let hydrating = false
let reloadTimer: number | undefined
let timelineTimer: number | undefined
let urlTimer: number | undefined
let writtenQuery: Record<string, string> | null = null

/** 左侧信息列与右侧轨道共用同一份行数据，行高和对齐由 boardRows 保证。 */
const boardRows = computed(() => buildBoardRows({
  projects: workspace.projects,
  folders: workspace.folders,
  timelineRows: workspace.timeline?.rows ?? [],
  expandedProjects: workspace.expandedProjects,
  milestonesByProject: workspace.milestonesCache,
  importanceThreshold: workspace.importanceThreshold,
  hasMore: workspace.hasMoreProjects,
  total: workspace.projectsTotal
}))

function normalizeQuery(query: LocationQuery | Record<string, string>): string {
  const entries = Object.entries(query)
    .filter(([, value]) => value !== undefined && value !== null && String(value) !== '')
    .map(([key, value]) => [
      key,
      Array.isArray(value) ? value.map((item) => String(item)).join(',') : String(value)
    ] as [string, string])
    .sort(([a], [b]) => a.localeCompare(b))
  return JSON.stringify(entries)
}

function syncUrl() {
  const query = workspace.buildQuery()
  if (normalizeQuery(query) === normalizeQuery(route.query)) {
    return
  }
  if (urlTimer !== undefined) {
    window.clearTimeout(urlTimer)
  }
  urlTimer = window.setTimeout(() => {
    urlTimer = undefined
    // 连续缩放时 URL 落盘晚于状态；记录写入值，避免路由回写把新视野拉回旧值。
    writtenQuery = query
    void router.replace({ query }).catch(() => { writtenQuery = null })
  }, 200)
}

function scheduleReload() {
  if (reloadTimer !== undefined) {
    window.clearTimeout(reloadTimer)
  }
  reloadTimer = window.setTimeout(() => {
    reloadTimer = undefined
    void workspace.loadAll()
  }, 220)
}

function scheduleTimeline() {
  if (timelineTimer !== undefined) {
    window.clearTimeout(timelineTimer)
  }
  timelineTimer = window.setTimeout(() => {
    timelineTimer = undefined
    // 缩放/居中引起的范围变化静默刷新，避免拖动时反复闪烁。
    void workspace.loadTimeline(true)
  }, 120)
}

async function hydrate(query: LocationQuery) {
  hydrating = true
  workspace.hydrateFromQuery(query)
  await nextTick()
  hydrating = false
}

async function openSelectedFromQuery() {
  if (workspace.selectedMilestoneId != null) {
    try {
      await workspace.openMilestoneDrawer(workspace.selectedMilestoneId, workspace.selectedProjectId)
    } catch {
      ElMessage.error('节点不存在或无权查看')
    }
  } else if (workspace.selectedProjectId != null) {
    await workspace.loadProjectMilestones(workspace.selectedProjectId)
  }
}

function onSelectProject(projectId: number) {
  void workspace.selectProject(projectId)
}

function onToggleProject(projectId: number) {
  workspace.toggleProject(projectId)
}

function onEditSubProject(subProject: TimelineSubProject, projectId: number) {
  workspace.openEditSubProject({ ...subProject, projectId })
}

function onOpenProject(projectId: number) {
  workspace.openProjectDrawer(projectId).catch(() => ElMessage.error('项目不存在或无权查看'))
}

function onSelectMilestone(milestoneId: number, projectId: number) {
  workspace.openMilestoneDrawer(milestoneId, projectId)
    .catch(() => ElMessage.error('节点不存在或无权查看'))
}

function onSelectMilestoneFromCard(milestoneId: number) {
  workspace.openMilestoneDrawer(milestoneId, workspace.selectedProjectId)
    .catch(() => ElMessage.error('节点不存在或无权查看'))
}

function onZoom(payload: { px: number; anchor: string }) {
  workspace.setZoomPx(payload.px, payload.anchor)
}

function onThresholdChange(value: number) {
  workspace.importanceThreshold = value
}

watch(
  () => [
    workspace.filters.keyword,
    workspace.filters.typeCode,
    workspace.filters.status,
    workspace.filters.filterFrom,
    workspace.filters.filterTo
  ],
  () => {
    if (!hydrating) {
      scheduleReload()
    }
  }
)

watch(
  () => [workspace.viewFrom, workspace.viewTo],
  () => {
    if (!hydrating) {
      scheduleTimeline()
    }
  }
)

watch(
  () => JSON.stringify(workspace.buildQuery()),
  () => {
    if (!hydrating) {
      syncUrl()
    }
  }
)

watch(
  () => route.query,
  async (query) => {
    if (hydrating) {
      return
    }
    if (normalizeQuery(query) === normalizeQuery(workspace.buildQuery())) {
      writtenQuery = null
      return
    }
    // 自己写入的 URL：忽略，避免缩放期间把刚更新的视野回滚。
    if (writtenQuery && normalizeQuery(query) === normalizeQuery(writtenQuery)) {
      writtenQuery = null
      return
    }
    await hydrate(query)
    await workspace.loadAll()
    await openSelectedFromQuery()
  },
  { deep: true }
)

onMounted(async () => {
  await dictionaries.load()
  await hydrate(route.query)
  await workspace.loadAll()
  await openSelectedFromQuery()
})

onBeforeUnmount(() => {
  if (reloadTimer !== undefined) {
    window.clearTimeout(reloadTimer)
  }
  if (timelineTimer !== undefined) {
    window.clearTimeout(timelineTimer)
  }
  if (urlTimer !== undefined) {
    window.clearTimeout(urlTimer)
  }
})
</script>

<style scoped lang="scss">
.workspace {
  height: 100%;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
  background: var(--pms-surface);
}

.truncate-bar {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  font-size: 12px;
  color: var(--pms-warning);
  background: var(--pms-fill-soft);
  border-bottom: 1px solid var(--pms-border);
}

</style>
