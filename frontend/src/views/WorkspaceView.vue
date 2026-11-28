<template>
  <div class="workspace">
    <div class="workspace-body">
      <aside class="project-pane">
        <ProjectListPanel
          :projects="workspace.projects"
          :folders="workspace.folders"
          :total="workspace.projectsTotal"
          :loading="workspace.projectsLoading"
          :has-more="workspace.hasMoreProjects"
          :selected-id="workspace.selectedProjectId"
          @select="onSelectProject"
          @open-detail="onOpenProject"
          @load-more="workspace.loadMoreProjects"
        />
      </aside>

      <section class="timeline-pane" :class="{ 'has-cards': workspace.selectedProjectId != null }">
        <el-alert
          v-if="workspace.truncated"
          class="truncate-alert"
          type="warning"
          :closable="false"
          show-icon
          title="结果过多，已截断显示"
          description="请缩小筛选条件或时间范围以查看更多内容。"
        />
        <TimelineView
          v-if="workspace.timeline"
          :rows="workspace.timeline.rows"
          :view-from="workspace.viewFrom"
          :view-to="workspace.viewTo"
          :zoom="workspace.zoom"
          :selected-project-id="workspace.selectedProjectId"
          :selected-milestone-id="workspace.selectedMilestoneId"
          :loading="workspace.timelineLoading"
          @select-project="onSelectProject"
          @select-milestone="onSelectMilestone"
          @update-range="onUpdateRange"
          @reset-view="workspace.resetView()"
          @zoom="onZoom"
        />
        <div v-else class="timeline-loading">
          <el-skeleton :rows="8" animated />
        </div>
      </section>
    </div>

    <NodeCardPanel
      v-if="workspace.selectedProjectId != null"
      :project-name="workspace.selectedProjectName"
      :milestones="workspace.importanceFilteredMilestones"
      :total="workspace.nodeCounts.total"
      :shown="workspace.nodeCounts.shown"
      :threshold="workspace.importanceThreshold"
      :loading="workspace.projectMilestonesLoading"
      @update:threshold="onThresholdChange"
      @select="onSelectMilestone"
    />

    <ProjectDrawer v-if="workspace.drawer === 'project'" />
    <MilestoneDrawer v-if="workspace.drawer === 'milestone'" />
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute, useRouter, type LocationQuery } from 'vue-router'
import { ElMessage } from 'element-plus'
import ProjectListPanel from '@/components/projects/ProjectListPanel.vue'
import TimelineView from '@/components/timeline/TimelineView.vue'
import NodeCardPanel from '@/components/milestones/NodeCardPanel.vue'
import ProjectDrawer from '@/components/projects/ProjectDrawer.vue'
import MilestoneDrawer from '@/components/milestones/MilestoneDrawer.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import type { ZoomLevel } from '@/components/timeline/timelineMath'

const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

let hydrating = false
let reloadTimer: number | undefined
let timelineTimer: number | undefined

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
  void router.replace({ query }).catch(() => undefined)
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
    void workspace.loadTimeline()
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

function onOpenProject(projectId: number) {
  workspace.openProjectDrawer(projectId).catch(() => ElMessage.error('项目不存在或无权查看'))
}

function onSelectMilestone(milestoneId: number) {
  workspace.openMilestoneDrawer(milestoneId, workspace.selectedProjectId)
    .catch(() => ElMessage.error('节点不存在或无权查看'))
}

function onUpdateRange(range: { from: string; to: string }) {
  workspace.setViewRange(range.from, range.to)
}

function onZoom(level: ZoomLevel) {
  workspace.zoomTo(level)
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
})
</script>

<style scoped lang="scss">
.workspace {
  height: 100%;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
}

.workspace-body {
  flex: 1;
  min-height: 0;
  display: flex;
}

.project-pane {
  width: 300px;
  flex: 0 0 300px;
  min-height: 0;
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  display: flex;
  flex-direction: column;
}

.timeline-pane {
  flex: 1;
  min-width: 0;
  min-height: 0;
  position: relative;
  display: flex;
  flex-direction: column;
}

.timeline-pane.has-cards {
  padding-bottom: 148px;
  box-sizing: border-box;
}

.timeline-loading {
  padding: 24px;
}

.truncate-alert {
  position: absolute;
  top: 8px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 6;
  max-width: 520px;
  box-shadow: 0 6px 20px rgba(15, 23, 42, 0.12);
}
</style>
