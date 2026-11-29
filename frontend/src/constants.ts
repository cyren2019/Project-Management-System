import type {
  FieldType,
  GlobalRole,
  MilestoneStatus,
  NotificationType,
  ProjectRole,
  ProjectStatus
} from '@/types'

export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export const PROJECT_STATUS_OPTIONS: { value: ProjectStatus; label: string }[] = [
  { value: 'NOT_STARTED', label: '未开始' },
  { value: 'IN_PROGRESS', label: '进行中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'TERMINATED', label: '已终止' },
  { value: 'ARCHIVED', label: '已归档' }
]

export const PROJECT_STATUS_LABELS: Record<ProjectStatus, string> = {
  NOT_STARTED: '未开始',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  TERMINATED: '已终止',
  ARCHIVED: '已归档'
}

export const PROJECT_STATUS_TAG: Record<ProjectStatus, TagType> = {
  NOT_STARTED: 'info',
  IN_PROGRESS: 'primary',
  COMPLETED: 'success',
  TERMINATED: 'danger',
  ARCHIVED: 'info'
}

export const MILESTONE_STATUS_OPTIONS: { value: MilestoneStatus; label: string }[] = [
  { value: 'PENDING', label: '待完成' },
  { value: 'DONE', label: '已完成' },
  { value: 'CANCELED', label: '已取消' }
]

export const MILESTONE_STATUS_LABELS: Record<MilestoneStatus, string> = {
  PENDING: '待完成',
  DONE: '已完成',
  CANCELED: '已取消'
}

export const MILESTONE_STATUS_TAG: Record<MilestoneStatus, TagType> = {
  PENDING: 'warning',
  DONE: 'success',
  CANCELED: 'info'
}

export const PROJECT_ROLE_OPTIONS: { value: ProjectRole; label: string }[] = [
  { value: 'MANAGER', label: '管理者' },
  { value: 'MEMBER', label: '成员' },
  { value: 'VIEWER', label: '只读' }
]

export const PROJECT_ROLE_LABELS: Record<ProjectRole, string> = {
  OWNER: '负责人',
  MANAGER: '管理者',
  MEMBER: '成员',
  VIEWER: '只读'
}

export const GLOBAL_ROLE_OPTIONS: { value: GlobalRole; label: string }[] = [
  { value: 'SYS_ADMIN', label: '系统管理员' },
  { value: 'PROJECT_ADMIN', label: '项目管理员' },
  { value: 'USER', label: '普通用户' }
]

export const GLOBAL_ROLE_LABELS: Record<GlobalRole, string> = {
  SYS_ADMIN: '系统管理员',
  PROJECT_ADMIN: '项目管理员',
  USER: '普通用户'
}

export const IMPORTANCE_LABELS = ['', '低', '较低', '中', '较高', '高']

export const FIELD_TYPE_OPTIONS: { value: FieldType; label: string }[] = [
  { value: 'TEXT', label: '单行文本' },
  { value: 'TEXTAREA', label: '多行文本' },
  { value: 'NUMBER', label: '数字' },
  { value: 'DATE', label: '日期' },
  { value: 'SELECT', label: '单选' },
  { value: 'MULTI_SELECT', label: '多选' },
  { value: 'USER', label: '用户' }
]

/** 项目变更记录的动作短标签（详细文案由后端 summary 提供）。 */
export const ACTIVITY_ACTION_LABELS: Record<string, string> = {
  PROJECT_OWNER_CHANGED: '负责人变更',
  MEMBER_ADDED: '添加成员',
  MEMBER_ROLE_CHANGED: '角色变更',
  MEMBER_REMOVED: '移除成员',
  PROJECT_TRANSFER_REQUESTED: '转让申请',
  PROJECT_TRANSFER_ACCEPTED: '转让已接受',
  PROJECT_TRANSFER_REJECTED: '转让被拒绝',
  PROJECT_TRANSFER_CANCELED: '转让已撤回',
  PROJECT_ARCHIVED: '项目归档',
  PROJECT_RESTORED: '项目恢复'
}

/** 日志中心分类与级别展示。 */
export const LOG_CATEGORY_LABELS: Record<string, string> = {
  SYSTEM: '系统日志',
  FAULT: '故障日志',
  ALERT: '告警日志',
  NOTIFICATION: '通知日志',
  PROJECT: '项目日志',
  PERMISSION: '权限日志'
}

export const LOG_CATEGORY_TAG: Record<string, TagType> = {
  SYSTEM: 'info',
  FAULT: 'danger',
  ALERT: 'warning',
  NOTIFICATION: 'primary',
  PROJECT: 'success',
  PERMISSION: 'info'
}

export const LOG_LEVEL_TAG: Record<string, TagType> = {
  INFO: 'info',
  WARN: 'warning',
  ERROR: 'danger'
}

export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  PROJECT_MEMBER_ADDED: '加入项目',
  MILESTONE_ASSIGNED: '节点指派',
  MILESTONE_DUE_SOON: '即将到期',
  MILESTONE_OVERDUE: '节点逾期',
  PROJECT_TRANSFER_REQUESTED: '转让申请',
  PROJECT_TRANSFER_ACCEPTED: '转让已接受',
  PROJECT_TRANSFER_REJECTED: '转让被拒绝',
  PROJECT_TRANSFER_CANCELED: '转让已撤回'
}
