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
  TimelineResponse,
  TimelineRow
} from '@/types'
import type { ZoomLevel } from '@/components/timeline/timelineMath'
import {
  addDays,
  addMonths,
  centerDateOf,
  endOfMonth,
  parseDate,
  startOfMonth,
  todayString
} from '@/utils/date'

export type DrawerKind = 'project' | 'milestone' | null

/** 项目列表每页条数，与后端 size 上限 200 对齐。 */
const PROJECT_PAGE_SIZE = 200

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

export const useWorkspaceStore = defineStore('workspace', () => {
  const filters = reactive<WorkspaceFilters>(emptyFilters())
  const viewFrom = ref(startOfMonth(todayString()))
  const viewTo = ref(endOfMonth(todayString()))
  const zoom = ref<ZoomLevel>('month')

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

  const projectMilestones = ref<MilestoneSummary[]>([])
  const projectMilestonesLoading = ref(false)
  const importanceThreshold = ref(1)

  const projectDialogOpen = ref(false)
  const editingProject = ref<ProjectDetail | null>(null)
  const milestoneDialogOpen = ref(false)
  const milestoneDialogProjectId = ref<number | null>(null)
  const milestoneDialogEdit = ref<MilestoneDetail | null>(null)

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

  async function loadTimeline() {
    timelineLoading.value = true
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
      timeline.value = result
      truncated.value = result.truncated
    } finally {
      timelineLoading.value = false
    }
  }

  async function loadAll() {
    await Promise.all([loadProjects(), loadTimeline()])
  }

  async function loadProjectMilestones(projectId: number) {
    projectMilestonesLoading.value = true
    try {
      projectMilestones.value = await milestoneApi.list(projectId)
    } catch {
      projectMilestones.value = []
    } finally {
      projectMilestonesLoading.value = false
    }
  }

  async function selectProject(projectId: number | null) {
    selectedProjectId.value = projectId
    selectedMilestoneId.value = null
    importanceThreshold.value = 1
    projectMilestones.value = []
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

  function zoomTo(next: ZoomLevel) {
    if (next === zoom.value) {
      return
    }
    const center = centerDateOf(viewFrom.value, viewTo.value)
    zoom.value = next
    if (next === 'quarter') {
      setViewRange(startOfMonth(addMonths(center, -1)), endOfMonth(addMonths(center, 1)))
    } else {
      setViewRange(startOfMonth(center), endOfMonth(center))
    }
  }

  function resetView() {
    const project = projectDetail.value?.id === selectedProjectId.value
      ? projectDetail.value
      : selectedRow.value?.project ?? projects.value.find((p) => p.id === selectedProjectId.value)
    if (project) {
      const from = addDays(project.startDate, -7)
      const to = addDays(project.plannedEndDate, 7)
      const days = parseDate(to).diff(parseDate(from), 'day')
      zoom.value = days > 120 ? 'quarter' : 'month'
      setViewRange(from, to)
      return
    }
    zoom.value = 'month'
    setViewRange(startOfMonth(todayString()), endOfMonth(todayString()))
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
    milestoneDialogEdit.value = null
    milestoneDialogOpen.value = true
  }

  function openEditMilestone(milestone: MilestoneDetail) {
    milestoneDialogProjectId.value = milestone.project.id
    milestoneDialogEdit.value = milestone
    milestoneDialogOpen.value = true
  }

  function closeMilestoneDialog() {
    milestoneDialogOpen.value = false
    milestoneDialogProjectId.value = null
    milestoneDialogEdit.value = null
  }

  function hydrateFromQuery(query: LocationQuery) {
    filters.keyword = queryString(query.q)
    filters.typeCode = queryString(query.type)
    filters.status = queryString(query.status)
    filters.filterFrom = queryString(query.from)
    filters.filterTo = queryString(query.to)
    const vf = queryString(query.vf)
    const vt = queryString(query.vt)
    viewFrom.value = validDate(vf) ? vf : startOfMonth(todayString())
    viewTo.value = validDate(vt) ? vt : endOfMonth(todayString())
    zoom.value = queryString(query.zoom) === 'quarter' ? 'quarter' : 'month'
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
    if (zoom.value === 'quarter') query.zoom = 'quarter'
    if (selectedProjectId.value != null) query.project = String(selectedProjectId.value)
    if (selectedMilestoneId.value != null) query.milestone = String(selectedMilestoneId.value)
    return query
  }

  return {
    filters,
    viewFrom,
    viewTo,
    zoom,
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
    importanceThreshold,
    projectDialogOpen,
    editingProject,
    milestoneDialogOpen,
    milestoneDialogProjectId,
    milestoneDialogEdit,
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
    loadProjectDetail,
    loadMilestoneDetail,
    selectProject,
    openProjectDrawer,
    openMilestoneDrawer,
    closeDrawer,
    refreshAfterProjectChange,
    refreshAfterMilestoneChange,
    refreshAfterMilestoneDelete,
    resetFilters,
    setViewRange,
    zoomTo,
    resetView,
    openCreateProject,
    openEditProject,
    closeProjectDialog,
    openCreateMilestone,
    openEditMilestone,
    closeMilestoneDialog,
    hydrateFromQuery,
    buildQuery
  }
})
