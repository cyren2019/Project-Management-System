import type {
  MilestoneSummary,
  ProjectListItem,
  TimelineRow,
  TimelineSubProject
} from '@/types'
import { parseDate, todayString } from '@/utils/date'

/** 行高是左右严格对齐的唯一来源：左信息格与右轨道共用同一个固定高度。 */
export const PROJECT_ROW_H = 68
export const SUB_PROJECT_ROW_H = 34
export const MILESTONE_ROW_H = 34
export const GROUP_ROW_H = 34
export const LOADING_ROW_H = 34
export const MORE_ROW_H = 44

/** 用户视角的项目分类：负责 / 参与 / 公开。 */
export type ProjectGroup = 'owner' | 'member' | 'public'

export const PROJECT_GROUPS: { group: ProjectGroup; key: string; label: string }[] = [
  { group: 'owner', key: 'group:owner', label: '负责项目' },
  { group: 'member', key: 'group:member', label: '参与项目' },
  { group: 'public', key: 'group:public', label: '公开项目' }
]

/** 顶层分组行：负责项目 / 参与项目 / 公开项目。 */
export interface BoardGroupRow {
  kind: 'group'
  key: string
  label: string
  group: ProjectGroup
  count: number
}

export interface BoardProjectRow {
  kind: 'project'
  key: string
  project: ProjectListItem
  timeline: TimelineRow | null
  expanded: boolean
  /** 祖先分组键，任一折叠即隐藏本行。 */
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
  | BoardGroupRow
  | BoardProjectRow
  | BoardSubProjectRow
  | BoardMilestoneRow
  | BoardLoadingRow
  | BoardMoreRow

export interface BoardInput {
  projects: ProjectListItem[]
  /** 当前登录用户，用于把项目归入负责/参与/公开。 */
  currentUserId: number | null
  timelineRows: TimelineRow[]
  expandedProjects: number[]
  milestonesByProject: Record<number, MilestoneSummary[]>
  importanceThreshold: number
  hasMore?: boolean
  total?: number
  /** 注入“今天”，方便测试；默认取系统日期。 */
  today?: string
}

function sortProjects(items: ProjectListItem[]): ProjectListItem[] {
  return [...items].sort((a, b) => {
    const byStart = a.startDate.localeCompare(b.startDate)
    return byStart !== 0 ? byStart : a.id - b.id
  })
}

/** 当前用户与项目的关系：负责人 → 参与（成员）→ 公开（其余可见项目）。 */
export function projectGroupOf(project: ProjectListItem, currentUserId: number | null): ProjectGroup {
  if (project.memberRole) {
    return project.memberRole === 'OWNER' ? 'owner' : 'member'
  }
  if (currentUserId != null && project.owner?.id === currentUserId) {
    return 'owner'
  }
  return 'public'
}

export function buildBoardRows(input: BoardInput): BoardRow[] {
  const today = input.today ?? todayString()
  const timelineByProject = new Map<number, TimelineRow>(
    input.timelineRows.map((row) => [row.project.id, row]))
  const expanded = new Set(input.expandedProjects)
  const rows: BoardRow[] = []

  if (input.projects.length === 0) {
    return rows
  }

  const byGroup = new Map<ProjectGroup, ProjectListItem[]>()
  for (const project of input.projects) {
    const group = projectGroupOf(project, input.currentUserId)
    const bucket = byGroup.get(group)
    if (bucket) {
      bucket.push(project)
    } else {
      byGroup.set(group, [project])
    }
  }

  for (const def of PROJECT_GROUPS) {
    const projects = sortProjects(byGroup.get(def.group) ?? [])
    rows.push({
      kind: 'group',
      key: def.key,
      label: def.label,
      group: def.group,
      count: projects.length
    })
    const path = [def.key]

    for (const project of projects) {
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
    case 'group':
      return GROUP_ROW_H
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
