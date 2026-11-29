export type GlobalRole = 'SYS_ADMIN' | 'PROJECT_ADMIN' | 'USER'
export type UserStatus = 'ACTIVE' | 'DISABLED'
export type ProjectRole = 'OWNER' | 'MANAGER' | 'MEMBER' | 'VIEWER'
export type ProjectStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'TERMINATED' | 'ARCHIVED'
export type ProjectVisibility = 'PUBLIC' | 'PRIVATE'
export type MilestoneStatus = 'PENDING' | 'DONE' | 'CANCELED'
export type DictCategory = 'PROJECT_TYPE' | 'MILESTONE_TYPE'
export type TemplateStatus = 'DRAFT' | 'PUBLISHED'
export type FieldType = 'TEXT' | 'TEXTAREA' | 'NUMBER' | 'DATE' | 'SELECT' | 'MULTI_SELECT' | 'USER'
export type NotificationType =
  | 'PROJECT_MEMBER_ADDED'
  | 'MILESTONE_ASSIGNED'
  | 'MILESTONE_DUE_SOON'
  | 'MILESTONE_OVERDUE'
  | 'PROJECT_TRANSFER_REQUESTED'
  | 'PROJECT_TRANSFER_ACCEPTED'
  | 'PROJECT_TRANSFER_REJECTED'
  | 'PROJECT_TRANSFER_CANCELED'

export type TransferStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELED'

export interface TransferRequest {
  id: number
  projectId: number
  projectName: string
  fromUser: UserRef
  toUser: UserRef
  status: TransferStatus
  message?: string | null
  createdAt: string
  resolvedAt?: string | null
}

export interface CreateTransferPayload {
  toUserId: number
  password: string
  message?: string | null
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export interface DictRef {
  code: string
  label: string
  color?: string | null
}

export interface UserRef {
  id: number
  displayName: string
}

export interface User {
  id: number
  username: string
  displayName: string
  email?: string | null
  phone?: string | null
  globalRole: GlobalRole
  status: UserStatus
  mustChangePassword: boolean
  lastLoginAt?: string | null
  createdAt?: string | null
}

export interface UserLookupItem {
  id: number
  username: string
  displayName: string
}

export interface DictItem {
  id?: number
  category: DictCategory
  code: string
  label: string
  color?: string | null
  sortOrder?: number
  enabled?: boolean
}

export type DictionaryMap = Record<DictCategory, DictItem[]>

export interface TemplateField {
  id?: number
  fieldKey: string
  label: string
  fieldType: FieldType
  required: boolean
  options: string[]
  helpText?: string | null
  sortOrder?: number
}

export interface Template {
  id: number
  name: string
  version: number
  status: TemplateStatus
  sourceTemplateId?: number | null
  publishedAt?: string | null
  fields?: TemplateField[]
  fieldCount?: number
}

export interface ProjectPermissions {
  canEdit: boolean
  canManageMembers: boolean
  canArchive: boolean
  canTransferOwner: boolean
  canCreateMilestone: boolean
  canManageSubProjects: boolean
}

export interface ProjectMember {
  userId: number
  username?: string | null
  displayName: string
  projectRole: ProjectRole
  joinedAt?: string | null
}

export interface ProjectFolder {
  id: number
  name: string
  sortOrder?: number
}

export interface ProjectListItem {
  id: number
  /** 面向用户的全局唯一编号，如 PMS-2026-000123。 */
  code: string
  name: string
  description?: string | null
  type: DictRef
  status: ProjectStatus
  visibility: ProjectVisibility
  owner?: UserRef | null
  /** 当前登录用户在该项目中的角色；非成员为 null。 */
  memberRole?: ProjectRole | null
  startDate: string
  plannedEndDate: string
  actualEndDate?: string | null
  progress: number
  milestoneTotal: number
  milestoneDone: number
  overdue: boolean
  folder?: ProjectFolder | null
  tags: string[]
  version: number
  /** 当前用户是否可归档/恢复该项目（OWNER 或全局管理员）。 */
  canArchive: boolean
  createdAt?: string | null
}

export interface ProjectDetail {
  id: number
  /** 面向用户的全局唯一编号，如 PMS-2026-000123。 */
  code: string
  name: string
  description?: string | null
  type: DictRef
  status: ProjectStatus
  visibility: ProjectVisibility
  owner?: UserRef | null
  members: ProjectMember[]
  startDate: string
  plannedEndDate: string
  actualEndDate?: string | null
  templateId?: number | null
  templateName?: string | null
  customValues: Record<string, unknown>
  folder?: ProjectFolder | null
  tags: string[]
  progress: number
  milestoneTotal: number
  milestoneDone: number
  overdue: boolean
  createdBy?: UserRef | null
  createdAt?: string | null
  updatedAt?: string | null
  version: number
  permissions: ProjectPermissions
}

export interface MilestonePermissions {
  canEdit: boolean
  canDelete: boolean
  canReport: boolean
  canUpload: boolean
  canMarkDone: boolean
}

export interface MilestoneSummary {
  id: number
  projectId: number
  name: string
  type: DictRef
  plannedDate: string
  importance: number
  status: MilestoneStatus
  completedDate?: string | null
  owner?: UserRef | null
  overdue: boolean
  version: number
}

export interface MilestoneProjectRef {
  id: number
  name: string
  status: ProjectStatus
  typeCode: string
}

export interface MilestoneDetail {
  id: number
  name: string
  type: DictRef
  plannedDate: string
  importance: number
  status: MilestoneStatus
  completedDate?: string | null
  owner?: UserRef | null
  overdue: boolean
  project: MilestoneProjectRef
  achievements?: string | null
  recentWork?: string | null
  nextPlan?: string | null
  attachments: AttachmentItem[]
  createdBy?: UserRef | null
  createdAt?: string | null
  updatedAt?: string | null
  version: number
  permissions: MilestonePermissions
}

export interface AttachmentItem {
  id: number
  fileName: string
  contentType: string
  sizeBytes: number
  uploadedBy?: UserRef | null
  createdAt?: string | null
}

export interface TimelineRange {
  from: string
  to: string
}

export interface TimelineProject {
  id: number
  name: string
  type: DictRef
  status: ProjectStatus
  visibility: ProjectVisibility
  owner?: UserRef | null
  startDate: string
  plannedEndDate: string
  actualEndDate?: string | null
  progress: number
  overdue: boolean
  /** 当前用户是否可管理该项目（决定看板上是否显示新建/编辑入口）。 */
  canManage?: boolean
}

export interface TimelineMilestone {
  id: number
  name: string
  type: DictRef
  plannedDate: string
  importance: number
  status: MilestoneStatus
  completedDate?: string | null
  owner?: UserRef | null
}

/** 子项目：挂在项目下、带起止时间的轻量排期项。 */
export interface SubProject {
  id: number
  projectId: number
  name: string
  startDate: string
  endDate: string
  version: number
}

export interface TimelineSubProject {
  id: number
  name: string
  startDate: string
  endDate: string
  version: number
}

export interface CreateSubProjectPayload {
  name: string
  startDate: string
  endDate: string
}

export interface UpdateSubProjectPayload extends CreateSubProjectPayload {
  version: number
}

export interface TimelineRow {
  project: TimelineProject
  subProjects?: TimelineSubProject[]
  milestones: TimelineMilestone[]
}

export interface TimelineResponse {
  range: TimelineRange
  rows: TimelineRow[]
  totalProjects: number
  totalMilestones: number
  truncated: boolean
}

export interface ProjectActivity {
  id: number
  action: string
  actor?: UserRef | null
  summary: string
  createdAt: string
}

export interface ProjectComment {
  id: number
  user: UserRef
  content: string
  createdAt: string
}

export type LogCategory =
  | 'SYSTEM'
  | 'FAULT'
  | 'ALERT'
  | 'NOTIFICATION'
  | 'PROJECT'
  | 'PERMISSION'

export type LogLevel = 'INFO' | 'WARN' | 'ERROR'

export interface LogItem {
  id: number
  category: LogCategory
  level: LogLevel
  action: string
  actor?: UserRef | null
  projectId?: number | null
  projectName?: string | null
  summary: string
  createdAt: string
}

export interface NotificationItem {
  id: number
  type: NotificationType
  title: string
  body: string
  projectId?: number | null
  milestoneId?: number | null
  transferRequestId?: number | null
  linkUrl?: string | null
  milestoneDeleted: boolean
  readAt?: string | null
  createdAt?: string | null
}

export interface DashboardSummary {
  totalProjects: number
  inProgress: number
  completed: number
  overdueMilestones: number
  dueIn7Days: number
  dueIn30Days: number
  statusCounts: Record<string, number>
  projectProgress: {
    id: number
    name: string
    status: ProjectStatus
    progress: number
    plannedEndDate: string
    ownerName?: string | null
  }[]
  overdueList: {
    id: number
    name: string
    projectId: number
    projectName: string
    plannedDate: string
    importance: number
    ownerName?: string | null
  }[]
}

export interface PublicSettings {
  allowUserCreateProject: boolean
  reminderDays: number
}

export interface ProjectQueryParams {
  keyword?: string
  type?: string
  status?: string
  filterFrom?: string
  filterTo?: string
  page?: number
  size?: number
  includeArchived?: boolean
}

export interface CreateProjectPayload {
  name: string
  description?: string | null
  typeCode: string
  visibility: ProjectVisibility
  ownerId: number
  startDate: string
  plannedEndDate: string
  templateId?: number | null
  folderName?: string | null
  tags?: string[]
  customValues: Record<string, unknown>
}

export interface UpdateProjectPayload extends CreateProjectPayload {
  status?: ProjectStatus
  version: number
}

export interface CreateMilestonePayload {
  name: string
  typeCode: string
  plannedDate: string
  importance: number
  ownerId?: number | null
  achievements?: string | null
  recentWork?: string | null
  nextPlan?: string | null
}

export interface UpdateMilestonePayload extends CreateMilestonePayload {
  status?: MilestoneStatus
  completedDate?: string | null
  version: number
}
