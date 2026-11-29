import { computed, reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import type { LocationQuery } from 'vue-router'
import { projectApi } from '@/api/projects'
import { milestoneApi } from '@/api/milestones'
import { timelineApi } from '@/api/timeline'
import { settingApi } from '@/api/settings'
import type {
  MilestoneDetail,
  MilestoneSummary,
  ProjectDetail,
  ProjectListItem,
  SubProject,
  TimelineResponse,
  TimelineRow
} from '@/types'
import {
  DEFAULT_PX_PER_DAY,
  centerWindowOn,
  clampPxPerDay,
  parseZoomParam,
  type ViewWindow
} from '@/components/timeline/timelineMath'
import {
  parseDate,
  todayString
} from '@/utils/date'

export type DrawerKind = 'project' | 'milestone' | null

/** 项目列表每页条数，与后端 size 上限 200 对齐。 */
const PROJECT_PAGE_SIZE = 200

const NODE_CARDS_KEY = 'pms.board.nodeCards'

function readNodeCardsVisible(): boolean {
  try {
    return localStorage.getItem(NODE_CARDS_KEY) === '1'
  } catch {
    return false
  }
}

export interface WorkspaceFilters {
  keyword: string
  typeCode: string
  status: string
  filterFrom: string
  filterTo: string
}

function emptyFilters(): WorkspaceFilters {
  return { keyword: '', typeCode: '', status: '', filterFrom: '', filterTo: '' }
}

function queryString(value: LocationQuery[string]): string {
  if (Array.isArray(value)) {
    return value.length > 0 ? String(value[0] ?? '') : ''
  }
  return value == null ? '' : String(value)
}

function queryNumber(value: LocationQuery[string]): number | null {
  const raw = queryString(value)
  const parsed = Number(raw)
  return raw && Number.isFinite(parsed) ? parsed : null
}

function validDate(value: string): boolean {
  return !!value && parseDate(value).isValid()
}

/** 初始窗口宽度（真实宽度由组件按视口重新适配）。 */
const INITIAL_VIEW_WIDTH = 1200

function initialWindow(px: number): ViewWindow {
  return centerWindowOn(todayString(), 0.5, px, INITIAL_VIEW_WIDTH)
}

export const useWorkspaceStore = defineStore('workspace', () => {
  const filters = reactive<WorkspaceFilters>(emptyFilters())
  const pxPerDay = ref(DEFAULT_PX_PER_DAY)
  const initial = initialWindow(pxPerDay.value)
  const viewFrom = ref(initial.from)
  const viewTo = ref(initial.to)
  const offsetDays = ref(initial.offsetDays)
  /** URL 是否恢复了显式视野（决定组件首屏居中还是按原视野重铺）。 */
  const hasUrlView = ref(false)

  const selectedProjectId = ref<number | null>(null)
  const selectedMilestoneId = ref<number | null>(null)
  const drawer = ref<DrawerKind>(null)

  const projects = ref<ProjectListItem[]>([])
  const projectsTotal = ref(0)
  const projectsLoading = ref(false)
  const projectsPage = ref(1)
  const hasMoreProjects = computed(() => projects.value.length < projectsTotal.value)
  const timeline = ref<TimelineResponse | null>(null)
  const timelineLoading = ref(false)
  const truncated = ref(false)

  const projectDetail = ref<ProjectDetail | null>(null)
  const milestoneDetail = ref<MilestoneDetail | null>(null)
  const detailLoading = ref(false)

  /** 按项目缓存节点列表：展开的每一行都能独立取数，切换选中不丢数据。 */
  const milestonesCache = reactive<Record<number, MilestoneSummary[]>>({})
  const milestonesLoading = reactive<Record<number, boolean>>({})
  const expandedProjects = ref<number[]>([])
  const nodeCardsVisible = ref(readNodeCardsVisible())
  const importanceThreshold = ref(1)

  const projectMilestones = computed<MilestoneSummary[]>(() =>
    selectedProjectId.value == null ? [] : milestonesCache[selectedProjectId.value] ?? [])
  const projectMilestonesLoading = computed(() =>
    selectedProjectId.value != null && !!milestonesLoading[selectedProjectId.value])

  const projectDialogOpen = ref(false)
  const editingProject = ref<ProjectDetail | null>(null)
  const milestoneDialogOpen = ref(false)
  const milestoneDialogProjectId = ref<number | null>(null)
  const subProjectDialogOpen = ref(false)
  const subProjectProjectId = ref<number | null>(null)
  const editingSubProject = ref<SubProject | null>(null)


  const allowUserCreateProject = ref(true)

  const selectedRow = computed<TimelineRow | null>(() => {
    if (!timeline.value || selectedProjectId.value == null) {
      return null
    }
    return timeline.value.rows.find((row) => row.project.id === selectedProjectId.value) ?? null
  })

  const selectedProjectName = computed(() => {
    if (projectDetail.value && projectDetail.value.id === selectedProjectId.value) {
      return projectDetail.value.name
    }
    if (selectedRow.value) {
      return selectedRow.value.project.name
    }
    return projects.value.find((p) => p.id === selectedProjectId.value)?.name ?? ''
  })

  const importanceFilteredMilestones = computed(() =>
    projectMilestones.value.filter((m) => (m.importance ?? 0) >= importanceThreshold.value))

  const nodeCounts = computed(() => ({
    shown: importanceFilteredMilestones.value.length,
    total: projectMilestones.value.length
  }))

  async function loadPublicSettings() {
    try {
      const settings = await settingApi.publicSettings()
      allowUserCreateProject.value = settings.allowUserCreateProject
    } catch {
      allowUserCreateProject.value = true
    }
  }

  function projectListQuery(page: number) {
    return {
      keyword: filters.keyword || undefined,
      type: filters.typeCode || undefined,
      status: filters.status || undefined,
      filterFrom: filters.filterFrom || undefined,
      filterTo: filters.filterTo || undefined,
      includeArchived: filters.status === 'ARCHIVED',
      page,
      size: PROJECT_PAGE_SIZE
    }
  }

  async function loadProjects() {
    projectsLoading.value = true
    try {
      const result = await projectApi.list(projectListQuery(1))
      projects.value = result.items
      projectsTotal.value = result.total
      projectsPage.value = 1
    } finally {
      projectsLoading.value = false
    }
  }

  async function loadMoreProjects() {
    if (!hasMoreProjects.value || projectsLoading.value) {
      return
    }
    projectsLoading.value = true
    try {
      const next = projectsPage.value + 1
      const result = await projectApi.list(projectListQuery(next))
      const known = new Set(projects.value.map((p) => p.id))
      projects.value = [...projects.value, ...result.items.filter((p) => !known.has(p.id))]
      projectsTotal.value = result.total
      projectsPage.value = next
    } finally {
      projectsLoading.value = false
    }
  }

  /** 缩放引起的范围刷新用 silent，避免拖动滑块时反复闪烁 loading。 */
  let timelineSeq = 0

  async function loadTimeline(silent = false) {
    const seq = ++timelineSeq
    if (!silent) {
      timelineLoading.value = true
    }
    try {
      const result = await timelineApi.get({
        from: viewFrom.value,
        to: viewTo.value,
        keyword: filters.keyword || undefined,
        type: filters.typeCode || undefined,
        status: filters.status || undefined,
        filterFrom: filters.filterFrom || undefined,
        filterTo: filters.filterTo || undefined
      })
      // 连续缩放时只保留最后一次请求的结果，避免乱序覆盖。
      if (seq !== timelineSeq) {
        return
      }
      timeline.value = result
      truncated.value = result.truncated
    } finally {
      if (!silent && seq === timelineSeq) {
        timelineLoading.value = false
      }
    }
  }

  async function loadAll() {
    await Promise.all([loadProjects(), loadTimeline()])
  }

  async function loadProjectMilestones(projectId: number) {
    milestonesLoading[projectId] = true
    try {
      milestonesCache[projectId] = await milestoneApi.list(projectId)
    } catch {
      milestonesCache[projectId] = []
    } finally {
      milestonesLoading[projectId] = false
    }
  }

  /** 展开时按需取数；已有缓存（含空列表）则不重复请求。 */
  function ensureProjectMilestones(projectId: number) {
    if (milestonesCache[projectId] || milestonesLoading[projectId]) {
      return
    }
    void loadProjectMilestones(projectId)
  }

  function toggleProject(projectId: number) {
    if (expandedProjects.value.includes(projectId)) {
      expandedProjects.value = expandedProjects.value.filter((id) => id !== projectId)
      return
    }
    expandedProjects.value = [...expandedProjects.value, projectId]
    ensureProjectMilestones(projectId)
  }

  function toggleNodeCards() {
    nodeCardsVisible.value = !nodeCardsVisible.value
    try {
      localStorage.setItem(NODE_CARDS_KEY, nodeCardsVisible.value ? '1' : '0')
    } catch {
      // 隐私模式下忽略
    }
  }

  async function selectProject(projectId: number | null) {
    selectedProjectId.value = projectId
    selectedMilestoneId.value = null
    importanceThreshold.value = 1
    if (projectId != null) {
      await loadProjectMilestones(projectId)
    }
  }

  async function loadProjectDetail(projectId: number) {
    detailLoading.value = true
    try {
      projectDetail.value = await projectApi.detail(projectId)
    } finally {
      detailLoading.value = false
    }
  }

  async function loadMilestoneDetail(milestoneId: number) {
    detailLoading.value = true
    try {
      milestoneDetail.value = await milestoneApi.detail(milestoneId)
    } finally {
      detailLoading.value = false
    }
  }

  async function openProjectDrawer(projectId: number) {
    selectedProjectId.value = projectId
    selectedMilestoneId.value = null
    drawer.value = 'project'
    await Promise.all([loadProjectDetail(projectId), loadProjectMilestones(projectId)])
  }

  async function openMilestoneDrawer(milestoneId: number, projectId?: number | null) {
    if (projectId != null && projectId !== selectedProjectId.value) {
      selectedProjectId.value = projectId
      importanceThreshold.value = 1
      void loadProjectMilestones(projectId)
    }
    selectedMilestoneId.value = milestoneId
    drawer.value = 'milestone'
    try {
      await loadMilestoneDetail(milestoneId)
      if (milestoneDetail.value && selectedProjectId.value == null) {
        selectedProjectId.value = milestoneDetail.value.project.id
        void loadProjectMilestones(milestoneDetail.value.project.id)
      }
    } catch (error) {
      drawer.value = null
      selectedMilestoneId.value = null
      throw error
    }
  }

  function closeDrawer() {
    drawer.value = null
    selectedMilestoneId.value = null
    milestoneDetail.value = null
  }

  async function refreshAfterProjectChange(projectId?: number | null) {
    await loadAll()
    if (projectId != null) {
      if (selectedProjectId.value === projectId) {
        if (drawer.value === 'project') {
          await loadProjectDetail(projectId)
        }
        await loadProjectMilestones(projectId)
      }
    }
  }

  async function refreshAfterMilestoneChange(milestoneId: number) {
    await loadAll()
    if (selectedProjectId.value != null) {
      await loadProjectMilestones(selectedProjectId.value)
    }
    if (drawer.value === 'milestone' && selectedMilestoneId.value === milestoneId) {
      await loadMilestoneDetail(milestoneId)
    }
  }

  /** 子项目只影响时间轴；新建后自动展开所属项目，保证新条形立即可见。 */
  async function refreshAfterSubProjectChange(projectId: number, expand = false) {
    if (expand && !expandedProjects.value.includes(projectId)) {
      expandedProjects.value = [...expandedProjects.value, projectId]
    }
    await loadTimeline()
  }

  function openCreateSubProject(projectId: number) {
    editingSubProject.value = null
    subProjectProjectId.value = projectId
    subProjectDialogOpen.value = true
  }

  function openEditSubProject(subProject: SubProject) {
    editingSubProject.value = subProject
    subProjectProjectId.value = subProject.projectId
    subProjectDialogOpen.value = true
  }

  function closeSubProjectDialog() {
    subProjectDialogOpen.value = false
    subProjectProjectId.value = null
    editingSubProject.value = null
  }

  async function refreshAfterMilestoneDelete(projectId: number) {
    closeDrawer()
    await loadAll()
    if (selectedProjectId.value != null) {
      await loadProjectMilestones(projectId)
    }
  }

  function resetFilters() {
    Object.assign(filters, emptyFilters())
  }

  function setViewRange(from: string, to: string) {
    if (!validDate(from) || !validDate(to)) {
      return
    }
    if (parseDate(to).isBefore(parseDate(from))) {
      viewFrom.value = to
      viewTo.value = from
    } else {
      viewFrom.value = from
      viewTo.value = to
    }
  }

  /** 组件按视口宽度算好的窗口：缩放 / 拖动 / 今天 / 适配宽度都走这里。 */
  function applyWindow(next: ViewWindow) {
    if (!validDate(next.from) || !validDate(next.to)) {
      return
    }
    pxPerDay.value = clampPxPerDay(next.px)
    offsetDays.value = Math.min(0.9999, Math.max(0, next.offsetDays))
    setViewRange(next.from, next.to)
  }

  function openCreateProject() {
    editingProject.value = null
    projectDialogOpen.value = true
  }

  function openEditProject(project: ProjectDetail) {
    editingProject.value = project
    projectDialogOpen.value = true
  }

  function closeProjectDialog() {
    projectDialogOpen.value = false
    editingProject.value = null
  }

  function openCreateMilestone(projectId: number) {
    milestoneDialogProjectId.value = projectId
    milestoneDialogOpen.value = true
  }

  function closeMilestoneDialog() {
    milestoneDialogOpen.value = false
    milestoneDialogProjectId.value = null
  }

  function hydrateFromQuery(query: LocationQuery) {
    filters.keyword = queryString(query.q)
    filters.typeCode = queryString(query.type)
    filters.status = queryString(query.status)
    filters.filterFrom = queryString(query.from)
    filters.filterTo = queryString(query.to)
    pxPerDay.value = parseZoomParam(queryString(query.zoom))
    const vf = queryString(query.vf)
    const vt = queryString(query.vt)
    const parsedOffset = Number.parseFloat(queryString(query.of))
    hasUrlView.value = validDate(vf) && validDate(vt)
    if (hasUrlView.value) {
      setViewRange(vf, vt)
      offsetDays.value = Number.isFinite(parsedOffset)
        ? Math.min(0.9999, Math.max(0, parsedOffset))
        : 0
    }
    // 无显式视野时保留组件已按视口适配的窗口（首屏 mount 后 hydrate 不覆盖）。
    selectedProjectId.value = queryNumber(query.project)
    selectedMilestoneId.value = queryNumber(query.milestone)
    drawer.value = selectedMilestoneId.value ? 'milestone' : null
  }

  function buildQuery(): Record<string, string> {
    const query: Record<string, string> = {
      vf: viewFrom.value,
      vt: viewTo.value
    }
    if (filters.keyword) query.q = filters.keyword
    if (filters.typeCode) query.type = filters.typeCode
    if (filters.status) query.status = filters.status
    if (filters.filterFrom) query.from = filters.filterFrom
    if (filters.filterTo) query.to = filters.filterTo
    if (Math.abs(pxPerDay.value - DEFAULT_PX_PER_DAY) > 0.001) {
      query.zoom = String(Number(pxPerDay.value.toFixed(2)))
    }
    if (offsetDays.value > 0.00005) {
      query.of = String(Number(offsetDays.value.toFixed(4)))
    }
    if (selectedProjectId.value != null) query.project = String(selectedProjectId.value)
    if (selectedMilestoneId.value != null) query.milestone = String(selectedMilestoneId.value)
    return query
  }

  return {
    filters,
    viewFrom,
    viewTo,
    pxPerDay,
    offsetDays,
    hasUrlView,
    selectedProjectId,
    selectedMilestoneId,
    drawer,
    projects,
    projectsTotal,
    projectsLoading,
    hasMoreProjects,
    timeline,
    timelineLoading,
    truncated,
    projectDetail,
    milestoneDetail,
    detailLoading,
    projectMilestones,
    projectMilestonesLoading,
    milestonesCache,
    milestonesLoading,
    expandedProjects,
    nodeCardsVisible,
    importanceThreshold,
    projectDialogOpen,
    editingProject,
    milestoneDialogOpen,
    milestoneDialogProjectId,
    subProjectDialogOpen,
    subProjectProjectId,
    editingSubProject,
    allowUserCreateProject,
    selectedRow,
    selectedProjectName,
    importanceFilteredMilestones,
    nodeCounts,
    loadPublicSettings,
    loadProjects,
    loadMoreProjects,
    loadTimeline,
    loadAll,
    loadProjectMilestones,
    ensureProjectMilestones,
    toggleProject,
    toggleNodeCards,
    loadProjectDetail,
    loadMilestoneDetail,
    selectProject,
    openProjectDrawer,
    openMilestoneDrawer,
    closeDrawer,
    refreshAfterProjectChange,
    refreshAfterMilestoneChange,
    refreshAfterMilestoneDelete,
    refreshAfterSubProjectChange,
    openCreateSubProject,
    openEditSubProject,
    closeSubProjectDialog,
    resetFilters,
    setViewRange,
    applyWindow,
    openCreateProject,
    openEditProject,
    closeProjectDialog,
    openCreateMilestone,
    closeMilestoneDialog,
    hydrateFromQuery,
    buildQuery
  }
})
