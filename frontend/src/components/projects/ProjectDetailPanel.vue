<template>
  <div class="detail-panel" v-loading="workspace.detailLoading">
    <template v-if="detail">
      <div class="detail-head">
        <div class="project-title">{{ detail.name }}</div>
        <div class="head-tags">
          <span class="type-dot" :style="{ background: detail.type.color || 'var(--pms-muted)' }" />
          <span class="type-label">{{ detail.type.label }}</span>
          <el-tag size="small" :type="PROJECT_STATUS_TAG[detail.status]">
            {{ PROJECT_STATUS_LABELS[detail.status] }}
          </el-tag>
          <el-tag v-if="detail.visibility === 'PRIVATE'" size="small" type="info" effect="plain">
            私有
          </el-tag>
          <el-tag v-if="detail.overdue" size="small" type="danger" effect="plain">已逾期</el-tag>
        </div>
      </div>

      <el-alert
        v-if="pendingTransfer"
        class="transfer-pending"
        type="info"
        :closable="false"
        show-icon
      >
        <template #title>
          转让申请待 {{ pendingTransfer.toUser.displayName }} 确认
          <el-button
            v-if="pendingTransfer.fromUser.id === auth.user?.id"
            text
            size="small"
            class="pending-cancel"
            @click="cancelTransfer"
          >
            撤回申请
          </el-button>
        </template>
      </el-alert>

      <el-alert
        v-if="detail.status === 'ARCHIVED'"
        class="archive-hint"
        type="info"
        :closable="false"
        show-icon
        :title="detail.permissions.canArchive
          ? '项目已归档：可编辑基本信息或恢复项目'
          : '项目已归档：仅可编辑基本信息'"
      />

      <div class="action-bar">
        <el-button
          v-if="detail.permissions.canEdit"
          type="primary"
          size="small"
          @click="workspace.openEditProject(detail)"
        >
          编辑项目
        </el-button>
        <el-button
          v-if="detail.permissions.canCreateMilestone && detail.status !== 'ARCHIVED'"
          size="small"
          @click="workspace.openCreateMilestone(detail.id)"
        >
          新建节点
        </el-button>
        <el-button
          v-if="detail.permissions.canManageSubProjects && detail.status !== 'ARCHIVED'"
          size="small"
          @click="workspace.openCreateSubProject(detail.id)"
        >
          新建子项目
        </el-button>
        <el-button
          v-if="detail.permissions.canTransferOwner && detail.owner?.id === auth.user?.id
            && detail.status !== 'ARCHIVED'"
          size="small"
          @click="transferVisible = true"
        >
          转让负责人
        </el-button>
        <el-button
          v-if="detail.permissions.canArchive && detail.status !== 'ARCHIVED'"
          size="small"
          type="danger"
          plain
          @click="archiveProject"
        >
          归档
        </el-button>
        <el-button
          v-if="detail.permissions.canArchive && detail.status === 'ARCHIVED'"
          size="small"
          type="primary"
          plain
          @click="restoreProject"
        >
          恢复项目
        </el-button>
      </div>

      <div class="section">
        <div class="section-title">基本信息</div>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="项目负责人">
            {{ detail.owner?.displayName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="项目编号">
            <span class="project-code">{{ detail.code }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="开始日期">{{ detail.startDate }}</el-descriptions-item>
          <el-descriptions-item label="预计结束">{{ detail.plannedEndDate }}</el-descriptions-item>
          <el-descriptions-item label="实际结束">{{ detail.actualEndDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.createdBy?.displayName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="项目进度" :span="2">
            <div class="progress-row">
              <el-progress
                :percentage="detail.progress"
                :stroke-width="8"
                :show-text="false"
                style="flex: 1"
              />
              <span>{{ detail.milestoneDone }}/{{ detail.milestoneTotal }} · {{ detail.progress }}%</span>
            </div>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="section">
        <div class="section-title">
          成员
          <span v-if="detail.permissions.canManageMembers" class="section-hint">
            可管理项目成员
          </span>
        </div>
        <div class="member-list">
          <div v-for="member in detail.members" :key="member.userId" class="member-row">
            <div class="member-name">
              <span class="avatar">{{ member.displayName.slice(0, 1) }}</span>
              <span class="member-label">{{ member.displayName }}</span>
              <span class="username">@{{ member.username }}</span>
            </div>
            <div class="member-actions">
              <el-select
                :model-value="member.projectRole"
                size="small"
                class="role-select"
                :disabled="!detail.permissions.canManageMembers || member.projectRole === 'OWNER'"
                @change="(value: ProjectRole) => changeRole(member, value)"
              >
                <el-option
                  v-for="role in allRoleOptions"
                  :key="role.value"
                  :label="role.label"
                  :value="role.value"
                  :disabled="role.value === 'OWNER' && member.projectRole !== 'OWNER'"
                />
              </el-select>
              <el-button
                v-if="detail.permissions.canManageMembers && member.projectRole !== 'OWNER'"
                text
                size="small"
                type="danger"
                @click="removeMember(member)"
              >
                移除
              </el-button>
            </div>
          </div>
        </div>

        <div v-if="detail.permissions.canManageMembers" class="add-member">
          <UserSelect
            v-model="newMemberId"
            size="small"
            :exclude-ids="memberUserIds"
            placeholder="选择用户"
            class="new-user"
          />
          <el-select v-model="newMemberRole" size="small" class="new-role">
            <el-option
              v-for="role in PROJECT_ROLE_OPTIONS"
              :key="role.value"
              :label="role.label"
              :value="role.value"
            />
          </el-select>
          <el-button size="small" type="primary" :disabled="newMemberId == null" @click="addMember">
            添加
          </el-button>
        </div>
      </div>

      <div class="section">
        <div class="section-title">项目描述</div>
        <div class="description">{{ detail.description || '暂无描述' }}</div>
      </div>

      <div v-if="customFieldRows.length" class="section">
        <div class="section-title">自定义字段</div>
        <el-descriptions :column="1" size="small" border>
          <el-descriptions-item
            v-for="row in customFieldRows"
            :key="row.key"
            :label="row.label"
          >
            {{ row.value }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="section">
        <div class="section-title">
          节点
          <span class="section-hint">{{ workspace.projectMilestones.length }} 个</span>
        </div>
        <div v-if="workspace.projectMilestones.length" class="milestone-list">
          <div
            v-for="milestone in workspace.projectMilestones"
            :key="milestone.id"
            class="milestone-row"
            @click="workspace.openMilestoneDrawer(milestone.id, detail.id)"
          >
            <span class="ms-dot" :style="{ background: milestone.type.color || 'var(--pms-muted)' }" />
            <span class="ms-name">{{ milestone.name }}</span>
            <span class="ms-date" :class="{ overdue: milestone.overdue }">{{ milestone.plannedDate }}</span>
            <el-tag size="small" :type="MILESTONE_STATUS_TAG[milestone.status]" effect="plain">
              {{ MILESTONE_STATUS_LABELS[milestone.status] }}
            </el-tag>
          </div>
        </div>
        <el-empty v-else description="暂无节点" :image-size="48" />
      </div>

      <div class="section">
        <div class="section-title">
          变更记录
          <span class="section-hint">{{ activities.length }} 条</span>
        </div>
        <ActivityLog :items="activities" empty-text="暂无负责人或权限变更记录" />
      </div>

      <div class="section">
        <div class="section-title">
          留言
          <span class="section-hint">{{ comments.length }} 条</span>
        </div>
        <div v-if="comments.length" class="comment-list">
          <div v-for="comment in comments" :key="comment.id" class="comment-row">
            <div class="comment-head">
              <span class="avatar">{{ comment.user.displayName.slice(0, 1) }}</span>
              <span class="comment-user">{{ comment.user.displayName }}</span>
              <span class="comment-time">{{ formatDateTime(comment.createdAt) }}</span>
              <el-button
                v-if="canDeleteComment(comment)"
                text
                size="small"
                type="danger"
                @click="deleteComment(comment)"
              >
                删除
              </el-button>
            </div>
            <div class="comment-content">{{ comment.content }}</div>
          </div>
        </div>
        <div v-else class="comment-empty">还没有留言，来说两句吧</div>
        <div class="comment-editor">
          <el-input
            v-model="commentText"
            type="textarea"
            :rows="2"
            maxlength="2000"
            show-word-limit
            placeholder="写下留言…"
          />
          <div class="comment-actions">
            <el-button
              type="primary"
              size="small"
              :loading="commentSending"
              :disabled="!commentText.trim()"
              @click="submitComment"
            >
              发送
            </el-button>
          </div>
        </div>
      </div>

      <el-dialog v-model="transferVisible" title="转让负责人" width="460px" append-to-body>
        <p class="transfer-hint">
          发送申请后，需对方在通知中心输入密码确认才会正式转让；确认前负责人保持不变。
        </p>
        <el-form label-width="88px" @submit.prevent>
          <el-form-item label="新负责人">
            <UserSelect
              v-model="transferUserId"
              :exclude-ids="ownerExcludeIds"
              placeholder="选择新负责人"
            />
          </el-form-item>
          <el-form-item label="当前密码">
            <el-input
              v-model="transferPassword"
              type="password"
              show-password
              placeholder="请输入当前账号密码"
            />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="transferVisible = false">取消</el-button>
          <el-button
            type="primary"
            :disabled="transferUserId == null || !transferPassword"
            :loading="transferSending"
            @click="requestTransfer"
          >
            发送申请
          </el-button>
        </template>
      </el-dialog>
    </template>

    <el-skeleton v-else :rows="10" animated />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { projectApi } from '@/api/projects'
import { commentApi } from '@/api/comments'
import { templateApi } from '@/api/templates'
import { ApiError, errorMessage } from '@/api/http'
import { transferApi } from '@/api/transfers'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import UserSelect from '@/components/common/UserSelect.vue'
import ActivityLog from '@/components/common/ActivityLog.vue'
import {
  MILESTONE_STATUS_LABELS,
  MILESTONE_STATUS_TAG,
  PROJECT_ROLE_LABELS,
  PROJECT_ROLE_OPTIONS,
  PROJECT_STATUS_LABELS,
  PROJECT_STATUS_TAG
} from '@/constants'
import type {
  ProjectActivity,
  ProjectComment,
  ProjectMember,
  ProjectRole,
  Template,
  TransferRequest
} from '@/types'

const workspace = useWorkspaceStore()
const auth = useAuthStore()

const templates = ref<Template[]>([])
const newMemberId = ref<number | null>(null)
const newMemberRole = ref<ProjectRole>('MEMBER')
const transferVisible = ref(false)
const transferUserId = ref<number | null>(null)
const transferPassword = ref('')
const transferSending = ref(false)
const pendingTransfer = ref<TransferRequest | null>(null)
const activities = ref<ProjectActivity[]>([])
const comments = ref<ProjectComment[]>([])
const commentText = ref('')
const commentSending = ref(false)

/** 切换选中项目时旧详情不应短暂串台。 */
const detail = computed(() => {
  const current = workspace.projectDetail
  return current && current.id === workspace.selectedProjectId ? current : null
})

const allRoleOptions = [
  { value: 'OWNER' as ProjectRole, label: PROJECT_ROLE_LABELS.OWNER },
  ...PROJECT_ROLE_OPTIONS
]

const memberUserIds = computed(() => detail.value?.members.map((member) => member.userId) ?? [])

const ownerExcludeIds = computed(() => {
  const ownerId = detail.value?.owner?.id
  return ownerId == null ? [] : [ownerId]
})

const customFieldRows = computed(() => {
  if (!detail.value) {
    return []
  }
  const template = templates.value.find((item) => item.id === detail.value?.templateId)
  if (!template) {
    return Object.entries(detail.value.customValues ?? {}).map(([key, value]) => ({
      key,
      label: key,
      value: displayValue(value)
    }))
  }
  return (template.fields ?? []).map((field) => ({
    key: field.fieldKey,
    label: field.label,
    value: displayValue(detail.value?.customValues?.[field.fieldKey])
  }))
})

function displayValue(value: unknown): string {
  if (value == null || value === '') {
    return '-'
  }
  if (Array.isArray(value)) {
    return value.length ? value.map((item) => String(item)).join('、') : '-'
  }
  if (typeof value === 'number') {
    return String(value)
  }
  return String(value)
}

function formatDateTime(value?: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

async function loadOptions() {
  try {
    templates.value = await templateApi.published()
  } catch {
    // options are non-critical for viewing
  }
}

watch(() => detail.value?.id, () => {
  newMemberId.value = null
  transferUserId.value = null
  void loadPending()
  void loadActivity()
  void loadComments()
}, { immediate: true })

// 密码只在单次操作内有效，打开/关闭转让弹窗都清空。
watch(transferVisible, () => {
  transferPassword.value = ''
})

onMounted(() => {
  void loadOptions()
})

async function loadPending() {
  if (!detail.value) {
    pendingTransfer.value = null
    return
  }
  try {
    pendingTransfer.value = await transferApi.pending(detail.value.id)
  } catch {
    pendingTransfer.value = null
  }
}

async function loadActivity() {
  if (!detail.value) {
    activities.value = []
    return
  }
  try {
    activities.value = await projectApi.activities(detail.value.id)
  } catch {
    activities.value = []
  }
}

async function loadComments() {
  if (!detail.value) {
    comments.value = []
    return
  }
  try {
    comments.value = await commentApi.list(detail.value.id)
  } catch {
    comments.value = []
  }
}

function canDeleteComment(comment: ProjectComment): boolean {
  return comment.user.id === auth.user?.id || !!detail.value?.permissions.canManageMembers
}

async function submitComment() {
  if (!detail.value || !commentText.value.trim()) {
    return
  }
  commentSending.value = true
  try {
    await commentApi.create(detail.value.id, commentText.value.trim())
    commentText.value = ''
    await loadComments()
    ElMessage.success('留言已发送')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    commentSending.value = false
  }
}

async function deleteComment(comment: ProjectComment) {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm('删除后不可恢复，确认删除该留言？', '删除留言', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await commentApi.remove(detail.value.id, comment.id)
    await loadComments()
    ElMessage.success('留言已删除')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function reload() {
  if (detail.value) {
    await workspace.refreshAfterProjectChange(detail.value.id)
  }
}

function passwordErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code === 'PASSWORD_MISMATCH') {
    return '密码错误，请重试'
  }
  if (error instanceof ApiError && error.code === 'PASSWORD_CONFIRM_LOCKED') {
    return error.message
  }
  return errorMessage(error)
}

async function changeRole(member: ProjectMember, role: ProjectRole) {
  if (!detail.value) {
    return
  }
  let currentPassword: string | undefined
  if (member.userId === auth.user?.id) {
    const confirmed = await ElMessageBox.prompt(
      '修改自己的项目角色需要验证当前账号密码。',
      '密码确认',
      {
        inputType: 'password',
        inputPlaceholder: '当前账号密码',
        inputValidator: (value: string) => (value ? true : '请输入密码')
      }
    ).catch(() => null)
    if (!confirmed) {
      return
    }
    currentPassword = confirmed.value
  }
  try {
    const members = await projectApi.updateMember(detail.value.id, member.userId, role,
      currentPassword)
    if (workspace.projectDetail) {
      workspace.projectDetail.members = members
    }
    ElMessage.success('成员角色已更新')
    await loadActivity()
  } catch (error) {
    ElMessage.error(passwordErrorMessage(error))
  }
}

async function removeMember(member: ProjectMember) {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm(`确认将 ${member.displayName} 移出项目？`, '移除成员', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    const members = await projectApi.removeMember(detail.value.id, member.userId)
    if (workspace.projectDetail) {
      workspace.projectDetail.members = members
    }
    ElMessage.success('成员已移除')
    await loadActivity()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function addMember() {
  if (!detail.value || newMemberId.value == null) {
    return
  }
  try {
    const members = await projectApi.addMember(detail.value.id, newMemberId.value, newMemberRole.value)
    if (workspace.projectDetail) {
      workspace.projectDetail.members = members
    }
    newMemberId.value = null
    ElMessage.success('成员已添加')
    await workspace.loadProjectMilestones(detail.value.id)
    await loadActivity()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function requestTransfer() {
  if (!detail.value || transferUserId.value == null) {
    return
  }
  if (!transferPassword.value) {
    ElMessage.warning('请输入当前账号密码')
    return
  }
  transferSending.value = true
  try {
    await transferApi.request(detail.value.id, {
      toUserId: transferUserId.value,
      password: transferPassword.value
    })
    transferVisible.value = false
    transferPassword.value = ''
    ElMessage.success('转让申请已发送，等待对方确认')
    await loadPending()
    await loadActivity()
  } catch (error) {
    ElMessage.error(passwordErrorMessage(error))
  } finally {
    transferSending.value = false
  }
}

async function cancelTransfer() {
  if (!pendingTransfer.value) {
    return
  }
  try {
    await ElMessageBox.confirm('撤回后对方将无法接受该转让申请，确认撤回？', '撤回转让申请', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await transferApi.cancel(pendingTransfer.value.id)
    ElMessage.success('转让申请已撤回')
    await loadPending()
    await loadActivity()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function archiveProject() {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm(
      '归档后项目将从默认列表与时间轴中隐藏，可在状态筛选「已归档」中恢复，确认归档？',
      '归档项目',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    const updated = await projectApi.archive(detail.value.id, detail.value.version)
    workspace.projectDetail = updated
    ElMessage.success('项目已归档')
    await reload()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function restoreProject() {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm(
      '恢复后项目将回到归档前状态并重新出现在列表与时间轴中，确认恢复？',
      '恢复项目',
      { type: 'info' }
    )
  } catch {
    return
  }
  try {
    const updated = await projectApi.restore(detail.value.id, detail.value.version)
    workspace.projectDetail = updated
    ElMessage.success('项目已恢复')
    await reload()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}
</script>

<style scoped lang="scss">
.detail-panel {
  padding: 0 2px 24px;
  min-height: 100%;
}

.detail-head {
  padding: 2px 0 12px;
}

.project-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--pms-text-strong);
  line-height: 1.4;
  word-break: break-word;
}

.head-tags {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.type-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.type-label {
  font-size: 12px;
  color: var(--pms-muted);
}

.archive-hint {
  margin-bottom: 8px;
}

.action-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 0 14px;
  border-bottom: 1px solid var(--pms-line-soft);
}

.project-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--pms-muted);
}

.section {
  margin-top: 16px;
}

.section-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--pms-text);
  margin-bottom: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--pms-muted-light);
}

.progress-row {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--pms-muted);
}

.member-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.member-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 8px;
  background: var(--pms-fill-soft);
  flex-wrap: wrap;
}

.member-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--pms-text-strong);
  min-width: 0;
}

.member-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.avatar {
  width: 24px;
  height: 24px;
  flex: 0 0 24px;
  border-radius: 50%;
  background: var(--pms-primary-soft);
  color: var(--pms-primary-strong);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
}

.username {
  font-size: 11px;
  color: var(--pms-muted-light);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.role-select {
  width: 96px;
}

.add-member {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.new-user {
  flex: 1;
  min-width: 120px;
}

.new-role {
  width: 104px;
}

.description {
  font-size: 13px;
  color: var(--pms-text-secondary);
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
  background: var(--pms-fill-soft);
  border-radius: 8px;
  padding: 10px 12px;
}

.milestone-list {
  display: flex;
  flex-direction: column;
}

.milestone-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 6px;
  border-bottom: 1px solid var(--pms-fill);
  cursor: pointer;
  font-size: 12px;
}

.milestone-row:hover {
  background: var(--pms-fill-soft);
}

.ms-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex: 0 0 7px;
}

.ms-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ms-date {
  color: var(--pms-muted);
}

.ms-date.overdue {
  color: var(--pms-danger);
}

.transfer-hint {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--pms-muted);
}

.transfer-pending {
  margin-top: 10px;
}

.pending-cancel {
  margin-left: 8px;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.comment-row {
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--pms-fill-soft);
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--pms-text-strong);
}

.comment-user {
  font-weight: 600;
}

.comment-time {
  color: var(--pms-muted-light);
  font-size: 11px;
}

.comment-head :deep(.el-button) {
  margin-left: auto;
}

.comment-content {
  margin-top: 4px;
  padding-left: 32px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--pms-text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
}

.comment-empty {
  padding: 4px 0 8px;
  font-size: 12px;
  color: var(--pms-muted-light);
}

.comment-editor {
  margin-top: 10px;
}

.comment-actions {
  margin-top: 6px;
  display: flex;
  justify-content: flex-end;
}
</style>
