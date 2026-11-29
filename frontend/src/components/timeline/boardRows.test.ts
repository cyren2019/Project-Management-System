import { describe, expect, it } from 'vitest'
import type { MilestoneSummary, ProjectFolder, ProjectListItem, TimelineRow } from '@/types'
import {
  FOLDER_ROW_H,
  MILESTONE_ROW_H,
  PROJECT_ROW_H,
  SUB_PROJECT_ROW_H,
  UNGROUPED_KEY,
  VISIBILITY_ROW_H,
  VIS_PRIVATE_KEY,
  VIS_PUBLIC_KEY,
  buildBoardRows,
  groupProjects,
  isProjectInView,
  rowHeight
} from './boardRows'

const folders: ProjectFolder[] = [
  { id: 1, name: 'A 组' },
  { id: 2, name: 'B 组' }
]

function project(overrides: Partial<ProjectListItem> & { id: number }): ProjectListItem {
  return {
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

describe('boardRows', () => {
  it('orders folder groups by folder list and puts ungrouped last', () => {
    const groups = groupProjects([
      project({ id: 1, folder: { id: 2, name: 'B 组' } }),
      project({ id: 2 }),
      project({ id: 3, folder: { id: 1, name: 'A 组' } })
    ], folders)
    expect(groups.map((group) => group.key)).toEqual(['1', '2', UNGROUPED_KEY])
    expect(groups[2].projects.map((item) => item.id)).toEqual([2])
  })

  it('sorts projects inside a group by start date then id', () => {
    const groups = groupProjects([
      project({ id: 1, startDate: '2026-12-01' }),
      project({ id: 2, startDate: '2026-11-01' }),
      project({ id: 3, startDate: '2026-11-01' })
    ], [])
    expect(groups[0].projects.map((item) => item.id)).toEqual([2, 3, 1])
  })

  it('falls back to ungrouped when the folder no longer exists', () => {
    const groups = groupProjects([
      project({ id: 1, folder: { id: 99, name: '已删除' } })
    ], folders)
    expect(groups).toHaveLength(1)
    expect(groups[0].key).toBe(UNGROUPED_KEY)
  })

  it('emits folder rows only when there is more than one group', () => {
    const single = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(single.map((row) => row.kind)).toEqual(['project'])

    const grouped = buildBoardRows({
      projects: [
        project({ id: 1, folder: { id: 1, name: 'A 组' } }),
        project({ id: 2, folder: { id: 2, name: 'B 组' } })
      ],
      folders,
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(grouped.map((row) => row.kind)).toEqual(['folder', 'project', 'folder', 'project'])
  })

  it('inserts milestone rows when a project is expanded and filters by importance', () => {
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows: [],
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
    expect(rows.map((row) => row.kind)).toEqual(['project', 'milestone', 'milestone'])
    const milestones = rows.filter((row) => row.kind === 'milestone')
    expect(milestones.map((row) => row.kind === 'milestone' && row.milestone.id)).toEqual([12, 11])
  })

  it('emits a loading row while an expanded project has no cached milestones', () => {
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows: [],
      expandedProjects: [1],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual(['project', 'milestone-loading'])
  })

  it('flags overdue pending milestones against the injected today', () => {
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows: [],
      expandedProjects: [1],
      milestonesByProject: {
        1: [
          milestone({ id: 11, plannedDate: '2026-11-10' }),
          milestone({ id: 12, plannedDate: '2026-11-20', status: 'DONE' })
        ]
      },
      importanceThreshold: 1,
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
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows,
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows[0].kind === 'project' && rows[0].timeline).toBe(timelineRows[0])
  })

  it('adds a load-more row when more pages exist', () => {
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1,
      hasMore: true,
      total: 320
    })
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
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows,
      expandedProjects: [1],
      milestonesByProject: { 1: [milestone({ id: 11 })] },
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual([
      'project', 'subproject', 'subproject', 'milestone'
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
    const rows = buildBoardRows({
      projects: [project({ id: 1 })],
      folders: [],
      timelineRows,
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual(['project'])
  })

  it('keeps row heights fixed per kind so panes stay aligned', () => {
    expect(rowHeight({
      kind: 'visibility', key: 'vis:PUBLIC', label: '公开项目', visibility: 'PUBLIC', count: 1
    })).toBe(VISIBILITY_ROW_H)
    expect(rowHeight({ kind: 'folder', key: 'f', label: 'x', count: 1, path: [] }))
      .toBe(FOLDER_ROW_H)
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

  it('splits public and private projects into collapsible visibility groups', () => {
    const rows = buildBoardRows({
      projects: [
        project({ id: 1 }),
        project({ id: 2, visibility: 'PRIVATE' }),
        project({ id: 3, visibility: 'PRIVATE' })
      ],
      folders: [],
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual(['visibility', 'project', 'visibility', 'project', 'project'])
    expect(rows[0]).toMatchObject({ key: VIS_PUBLIC_KEY, label: '公开项目', count: 1 })
    expect(rows[2]).toMatchObject({ key: VIS_PRIVATE_KEY, label: '私人项目', count: 2 })
    expect(rows[1].kind === 'project' && rows[1].path).toEqual([VIS_PUBLIC_KEY])
    expect(rows[3].kind === 'project' && rows[3].path).toEqual([VIS_PRIVATE_KEY])
  })

  it('nests folders under each visibility group with namespaced keys', () => {
    const rows = buildBoardRows({
      projects: [
        project({ id: 1, folder: { id: 1, name: 'A 组' } }),
        project({ id: 2, folder: { id: 2, name: 'B 组' } }),
        project({ id: 3, visibility: 'PRIVATE', folder: { id: 1, name: 'A 组' } })
      ],
      folders,
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual([
      'visibility', 'folder', 'project', 'folder', 'project', 'visibility', 'project'
    ])
    const publicFolder = rows[1]
    expect(publicFolder.kind === 'folder' && publicFolder.key).toBe(`${VIS_PUBLIC_KEY}|folder:1`)
    expect(publicFolder.kind === 'folder' && publicFolder.path).toEqual([VIS_PUBLIC_KEY])
    const privateFolderless = rows[6]
    expect(privateFolderless.kind === 'project' && privateFolderless.path).toEqual([VIS_PRIVATE_KEY])
  })

  it('skips the visibility layer when only one kind exists', () => {
    const rows = buildBoardRows({
      projects: [project({ id: 1, visibility: 'PRIVATE' })],
      folders: [],
      timelineRows: [],
      expandedProjects: [],
      milestonesByProject: {},
      importanceThreshold: 1
    })
    expect(rows.map((row) => row.kind)).toEqual(['project'])
    expect(rows[0].kind === 'project' && rows[0].path).toEqual([])
  })

  it('detects whether a project intersects the view range', () => {
    expect(isProjectInView(project({ id: 1 }), '2026-11-01', '2026-11-30')).toBe(true)
    expect(isProjectInView(project({ id: 1 }), '2027-01-01', '2027-01-31')).toBe(false)
  })
})
