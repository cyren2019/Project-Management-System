import { describe, expect, it } from 'vitest'
import type { MilestoneSummary, ProjectListItem, TimelineRow } from '@/types'
import {
  GROUP_ROW_H,
  MILESTONE_ROW_H,
  PROJECT_GROUPS,
  PROJECT_ROW_H,
  SUB_PROJECT_ROW_H,
  buildBoardRows,
  projectGroupOf,
  rowHeight
} from './boardRows'

const ownerGroup = PROJECT_GROUPS[0].key
const memberGroup = PROJECT_GROUPS[1].key
const publicGroup = PROJECT_GROUPS[2].key

function project(overrides: Partial<ProjectListItem> & { id: number }): ProjectListItem {
  return {
    code: `PMS-2026-${String(overrides.id).padStart(6, '0')}`,
    name: `项目 ${overrides.id}`,
    type: { code: 'DEV', label: '研发' },
    status: 'IN_PROGRESS',
    visibility: 'PUBLIC',
    startDate: '2026-11-01',
    plannedEndDate: '2026-12-31',
    progress: 0,
    milestoneTotal: 0,
    milestoneDone: 0,
    overdue: false,
    tags: [],
    version: 0,
    canArchive: false,
    ...overrides
  }
}

function milestone(overrides: Partial<MilestoneSummary> & { id: number }): MilestoneSummary {
  return {
    projectId: 1,
    name: `节点 ${overrides.id}`,
    type: { code: 'REVIEW', label: '评审' },
    plannedDate: '2026-11-20',
    importance: 3,
    status: 'PENDING',
    overdue: false,
    version: 1,
    ...overrides
  }
}

function rowsOf(projects: ProjectListItem[], extra: Partial<Parameters<typeof buildBoardRows>[0]> = {}) {
  return buildBoardRows({
    projects,
    currentUserId: 7,
    timelineRows: [],
    expandedProjects: [],
    milestonesByProject: {},
    importanceThreshold: 1,
    ...extra
  })
}

describe('boardRows', () => {
  it('classifies projects as owner, member or public', () => {
    const userId = 7
    expect(projectGroupOf(project({ id: 1, memberRole: 'OWNER' }), userId)).toBe('owner')
    expect(projectGroupOf(project({ id: 2, memberRole: 'MEMBER' }), userId)).toBe('member')
    expect(projectGroupOf(project({ id: 3, memberRole: 'VIEWER' }), userId)).toBe('member')
    expect(projectGroupOf(project({ id: 4 }), userId)).toBe('public')
    // memberRole 缺省时用负责人 id 兜底。
    expect(projectGroupOf(project({ id: 5, owner: { id: userId, displayName: '我' } }), userId))
      .toBe('owner')
  })

  it('always emits the three fixed groups with counts', () => {
    const rows = rowsOf([
      project({ id: 1, memberRole: 'OWNER' }),
      project({ id: 2, memberRole: 'MEMBER' }),
      project({ id: 3 })
    ])
    expect(rows.map((row) => row.kind)).toEqual([
      'group', 'project', 'group', 'project', 'group', 'project'
    ])
    expect(rows[0]).toMatchObject({ kind: 'group', key: ownerGroup, label: '负责项目', count: 1 })
    expect(rows[2]).toMatchObject({ kind: 'group', key: memberGroup, label: '参与项目', count: 1 })
    expect(rows[4]).toMatchObject({ kind: 'group', key: publicGroup, label: '公开项目', count: 1 })
    expect(rows[1].kind === 'project' && rows[1].path).toEqual([ownerGroup])
    expect(rows[3].kind === 'project' && rows[3].path).toEqual([memberGroup])
    expect(rows[5].kind === 'project' && rows[5].path).toEqual([publicGroup])
  })

  it('keeps empty groups visible when there are projects', () => {
    const rows = rowsOf([project({ id: 1 })])
    const groups = rows.filter((row) => row.kind === 'group')
    expect(groups).toHaveLength(3)
    expect(groups.map((row) => row.kind === 'group' && row.count)).toEqual([0, 0, 1])
  })

  it('sorts projects inside a group by start date then id', () => {
    const rows = rowsOf([
      project({ id: 1, startDate: '2026-12-01' }),
      project({ id: 2, startDate: '2026-11-01' }),
      project({ id: 3, startDate: '2026-11-01' })
    ])
    const ids = rows.filter((row) => row.kind === 'project').map((row) => row.kind === 'project' && row.project.id)
    expect(ids).toEqual([2, 3, 1])
  })

  it('inserts milestone rows when a project is expanded and filters by importance', () => {
    const rows = rowsOf([project({ id: 1 })], {
      expandedProjects: [1],
      milestonesByProject: {
        1: [
          milestone({ id: 11, plannedDate: '2026-11-25', importance: 2 }),
          milestone({ id: 12, plannedDate: '2026-11-10', importance: 4 }),
          milestone({ id: 13, plannedDate: '2026-11-15', importance: 1 })
        ]
      },
      importanceThreshold: 2,
      today: '2026-11-01'
    })
    expect(rows.map((row) => row.kind)).toEqual([
      'group', 'group', 'group', 'project', 'milestone', 'milestone'
    ])
    const milestones = rows.filter((row) => row.kind === 'milestone')
    expect(milestones.map((row) => row.kind === 'milestone' && row.milestone.id)).toEqual([12, 11])
  })

  it('emits a loading row while an expanded project has no cached milestones', () => {
    const rows = rowsOf([project({ id: 1 })], { expandedProjects: [1] })
    expect(rows.slice(3).map((row) => row.kind)).toEqual(['project', 'milestone-loading'])
  })

  it('flags overdue pending milestones against the injected today', () => {
    const rows = rowsOf([project({ id: 1 })], {
      expandedProjects: [1],
      milestonesByProject: {
        1: [
          milestone({ id: 11, plannedDate: '2026-11-10' }),
          milestone({ id: 12, plannedDate: '2026-11-20', status: 'DONE' })
        ]
      },
      today: '2026-11-15'
    })
    const milestones = rows.filter((row) => row.kind === 'milestone')
    expect(milestones.map((row) => row.kind === 'milestone' && row.overdue)).toEqual([true, false])
  })

  it('attaches timeline rows by project id', () => {
    const timelineRows: TimelineRow[] = [{
      project: {
        id: 1,
        name: '项目 1',
        type: { code: 'DEV', label: '研发' },
        status: 'IN_PROGRESS',
        visibility: 'PUBLIC',
        startDate: '2026-11-01',
        plannedEndDate: '2026-12-31',
        progress: 10,
        overdue: false
      },
      milestones: []
    }]
    const rows = rowsOf([project({ id: 1 })], { timelineRows })
    const projectRow = rows.find((row) => row.kind === 'project')
    expect(projectRow?.kind === 'project' && projectRow.timeline).toBe(timelineRows[0])
  })

  it('adds a load-more row when more pages exist', () => {
    const rows = rowsOf([project({ id: 1 })], { hasMore: true, total: 320 })
    expect(rows[rows.length - 1]).toMatchObject({ kind: 'more', shown: 1, total: 320 })
  })

  it('inserts sub-project rows before milestones when a project is expanded', () => {
    const timelineRows: TimelineRow[] = [{
      project: {
        id: 1,
        name: '项目 1',
        type: { code: 'DEV', label: '研发' },
        status: 'IN_PROGRESS',
        visibility: 'PUBLIC',
        startDate: '2026-11-01',
        plannedEndDate: '2026-12-31',
        progress: 10,
        overdue: false,
        canManage: true
      },
      subProjects: [
        { id: 102, name: '二期', startDate: '2026-11-10', endDate: '2026-11-20', version: 1 },
        { id: 101, name: '一期', startDate: '2026-11-01', endDate: '2026-11-05', version: 1 }
      ],
      milestones: []
    }]
    const rows = rowsOf([project({ id: 1 })], {
      timelineRows,
      expandedProjects: [1],
      milestonesByProject: { 1: [milestone({ id: 11 })] }
    })
    expect(rows.map((row) => row.kind)).toEqual([
      'group', 'group', 'group', 'project', 'subproject', 'subproject', 'milestone'
    ])
    const subProjects = rows.filter((row) => row.kind === 'subproject')
    expect(subProjects.map((row) => row.kind === 'subproject' && row.subProject.id))
      .toEqual([101, 102])
    expect(subProjects[0].kind === 'subproject' && subProjects[0].canManage).toBe(true)
  })

  it('hides sub-project rows until the project is expanded', () => {
    const timelineRows: TimelineRow[] = [{
      project: {
        id: 1,
        name: '项目 1',
        type: { code: 'DEV', label: '研发' },
        status: 'IN_PROGRESS',
        visibility: 'PUBLIC',
        startDate: '2026-11-01',
        plannedEndDate: '2026-12-31',
        progress: 10,
        overdue: false
      },
      subProjects: [
        { id: 101, name: '一期', startDate: '2026-11-01', endDate: '2026-11-05', version: 1 }
      ],
      milestones: []
    }]
    const rows = rowsOf([project({ id: 1 })], { timelineRows })
    expect(rows.filter((row) => row.kind === 'subproject')).toHaveLength(0)
  })

  it('keeps row heights fixed per kind so panes stay aligned', () => {
    expect(rowHeight({
      kind: 'group', key: ownerGroup, label: '负责项目', group: 'owner', count: 1
    })).toBe(GROUP_ROW_H)
    expect(rowHeight({
      kind: 'project', key: 'p', project: project({ id: 1 }), timeline: null, expanded: false, path: []
    })).toBe(PROJECT_ROW_H)
    expect(rowHeight({
      kind: 'subproject', key: 's', projectId: 1,
      subProject: { id: 1, name: '一期', startDate: '2026-11-01', endDate: '2026-11-05', version: 1 },
      color: '#000', canManage: true, path: []
    })).toBe(SUB_PROJECT_ROW_H)
    expect(rowHeight({
      kind: 'milestone', key: 'm', projectId: 1,
      milestone: milestone({ id: 1 }), overdue: false, path: []
    })).toBe(MILESTONE_ROW_H)
  })

  it('returns an empty board when there are no projects', () => {
    expect(rowsOf([])).toEqual([])
  })
})
