import type {
  MilestoneSummary,
  ProjectFolder,
  ProjectListItem,
  ProjectVisibility,
  TimelineRow,
  TimelineSubProject
} from '@/types'
import { parseDate, todayString } from '@/utils/date'

/** 行高是左右严格对齐的唯一来源：左信息格与右轨道共用同一个固定高度。 */
export const PROJECT_ROW_H = 68
export const SUB_PROJECT_ROW_H = 34
export const MILESTONE_ROW_H = 34
export const VISIBILITY_ROW_H = 34
export const FOLDER_ROW_H = 32
export const LOADING_ROW_H = 34
export const MORE_ROW_H = 44

export const UNGROUPED_KEY = '__ungrouped__'
export const VIS_PUBLIC_KEY = 'vis:PUBLIC'
export const VIS_PRIVATE_KEY = 'vis:PRIVATE'

/** 顶层分组：公开项目 / 私人项目。只在两类同时存在时出现。 */
export interface BoardVisibilityRow {
  kind: 'visibility'
  key: string
  label: string
  visibility: ProjectVisibility
  count: number
}

/** 二级分组：目录。key 已按可见性命名空间隔离，path 记录祖先分组键。 */
export interface BoardFolderRow {
  kind: 'folder'
  key: string
  label: string
  count: number
  path: string[]
}

export interface BoardProjectRow {
  kind: 'project'
  key: string
  project: ProjectListItem
  timeline: TimelineRow | null
  expanded: boolean
  /** 祖先分组键（可见性 → 目录），任一折叠即隐藏本行。 */
  path: string[]
}

export interface BoardSubProjectRow {
  kind: 'subproject'
  key: string
  projectId: number
  subProject: TimelineSubProject
  /** 继承父项目类型色，避免子项目各自配色。 */
  color: string
  canManage: boolean
  path: string[]
}

export interface BoardMilestoneRow {
  kind: 'milestone'
  key: string
  projectId: number
  milestone: MilestoneSummary
  overdue: boolean
  path: string[]
}

export interface BoardLoadingRow {
  kind: 'milestone-loading'
  key: string
  projectId: number
  path: string[]
}

export interface BoardMoreRow {
  kind: 'more'
  key: string
  shown: number
  total: number
}

export type BoardRow =
  | BoardVisibilityRow
  | BoardFolderRow
  | BoardProjectRow
  | BoardSubProjectRow
  | BoardMilestoneRow
  | BoardLoadingRow
  | BoardMoreRow

export interface BoardInput {
  projects: ProjectListItem[]
  folders: ProjectFolder[]
  timelineRows: TimelineRow[]
  expandedProjects: number[]
  milestonesByProject: Record<number, MilestoneSummary[]>
  importanceThreshold: number
  hasMore?: boolean
  total?: number
  /** 注入“今天”，方便测试；默认取系统日期。 */
  today?: string
}

interface Group {
  key: string
  label: string
  projects: ProjectListItem[]
}

const VISIBILITY_BUCKETS: { key: string; label: string; visibility: ProjectVisibility }[] = [
  { key: VIS_PUBLIC_KEY, label: '公开项目', visibility: 'PUBLIC' },
  { key: VIS_PRIVATE_KEY, label: '私人项目', visibility: 'PRIVATE' }
]

function sortProjects(items: ProjectListItem[]): ProjectListItem[] {
  return [...items].sort((a, b) => {
    const byStart = a.startDate.localeCompare(b.startDate)
    return byStart !== 0 ? byStart : a.id - b.id
  })
}

/** 目录顺序取目录列表本身，未分组始终排最后；与旧版项目列表保持一致。 */
export function groupProjects(projects: ProjectListItem[], folders: ProjectFolder[]): Group[] {
  const byFolder = new Map<string, ProjectListItem[]>()
  for (const project of projects) {
    const key = project.folder ? String(project.folder.id) : UNGROUPED_KEY
    const bucket = byFolder.get(key)
    if (bucket) {
      bucket.push(project)
    } else {
      byFolder.set(key, [project])
    }
  }

  const result: Group[] = []
  for (const folder of folders) {
    const items = byFolder.get(String(folder.id))
    if (items?.length) {
      result.push({ key: String(folder.id), label: folder.name, projects: sortProjects(items) })
      byFolder.delete(String(folder.id))
    }
  }
  // 引用了已不存在目录的项目，回落到未分组，避免丢行。
  const orphaned = [...byFolder.entries()]
    .filter(([key]) => key !== UNGROUPED_KEY)
    .flatMap(([, items]) => items)
  const ungrouped = [...(byFolder.get(UNGROUPED_KEY) ?? []), ...orphaned]
  if (ungrouped.length) {
    result.push({ key: UNGROUPED_KEY, label: '', projects: sortProjects(ungrouped) })
  }
  return result
}

export function buildBoardRows(input: BoardInput): BoardRow[] {
  const today = input.today ?? todayString()
  const timelineByProject = new Map<number, TimelineRow>(
    input.timelineRows.map((row) => [row.project.id, row]))
  const expanded = new Set(input.expandedProjects)
  const rows: BoardRow[] = []

  const buckets = VISIBILITY_BUCKETS
    .map((bucket) => ({
      ...bucket,
      projects: sortProjects(input.projects.filter((p) => p.visibility === bucket.visibility))
    }))
    .filter((bucket) => bucket.projects.length > 0)
  // 只有一类项目时不必加一层无意义的分组标题。
  const showVisibility = buckets.length > 1

  for (const bucket of buckets) {
    if (showVisibility) {
      rows.push({
        kind: 'visibility',
        key: bucket.key,
        label: bucket.label,
        visibility: bucket.visibility,
        count: bucket.projects.length
      })
    }
    const visibilityPath = showVisibility ? [bucket.key] : []

    const groups = groupProjects(bucket.projects, input.folders)
    const showFolders = groups.length > 1

    for (const group of groups) {
      const folderKey = showVisibility
        ? `${bucket.key}|folder:${group.key}`
        : `folder:${group.key}`
      const label = group.key === UNGROUPED_KEY ? '未分组' : group.label

      if (showFolders) {
        rows.push({
          kind: 'folder',
          key: folderKey,
          label,
          count: group.projects.length,
          path: visibilityPath
        })
      }
      const path = showFolders ? [...visibilityPath, folderKey] : visibilityPath

      for (const project of group.projects) {
        const isExpanded = expanded.has(project.id)
        const timelineRow = timelineByProject.get(project.id) ?? null
        rows.push({
          kind: 'project',
          key: `project:${project.id}`,
          project,
          timeline: timelineRow,
          expanded: isExpanded,
          path
        })
        if (!isExpanded) {
          continue
        }

        // 子项目排在节点之前：先看排期区间，再看单点节点。
        const subProjects = [...(timelineRow?.subProjects ?? [])].sort((a, b) => {
          const byStart = a.startDate.localeCompare(b.startDate)
          return byStart !== 0 ? byStart : a.id - b.id
        })
        for (const subProject of subProjects) {
          rows.push({
            kind: 'subproject',
            key: `subproject:${subProject.id}`,
            projectId: project.id,
            subProject,
            color: project.type.color || 'var(--pms-muted)',
            canManage: !!timelineRow?.project.canManage,
            path
          })
        }

        const milestones = input.milestonesByProject[project.id]
        if (!milestones) {
          rows.push({
            kind: 'milestone-loading',
            key: `loading:${project.id}`,
            projectId: project.id,
            path
          })
          continue
        }

        const visible = milestones
          .filter((milestone) => (milestone.importance ?? 0) >= input.importanceThreshold)
          .sort((a, b) => {
            const byDate = a.plannedDate.localeCompare(b.plannedDate)
            return byDate !== 0 ? byDate : a.id - b.id
          })
        for (const milestone of visible) {
          rows.push({
            kind: 'milestone',
            key: `milestone:${milestone.id}`,
            projectId: project.id,
            milestone,
            overdue: milestone.status === 'PENDING'
              && parseDate(milestone.plannedDate).isBefore(parseDate(today)),
            path
          })
        }
      }
    }
  }

  if (input.hasMore) {
    rows.push({
      kind: 'more',
      key: 'more',
      shown: input.projects.length,
      total: input.total ?? input.projects.length
    })
  }
  return rows
}

export function rowHeight(row: BoardRow): number {
  switch (row.kind) {
    case 'visibility':
      return VISIBILITY_ROW_H
    case 'folder':
      return FOLDER_ROW_H
    case 'subproject':
      return SUB_PROJECT_ROW_H
    case 'milestone':
      return MILESTONE_ROW_H
    case 'milestone-loading':
      return LOADING_ROW_H
    case 'more':
      return MORE_ROW_H
    default:
      return PROJECT_ROW_H
  }
}

export function isProjectInView(project: ProjectListItem, from: string, to: string): boolean {
  return project.startDate <= to && project.plannedEndDate >= from
}
