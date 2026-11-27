<template>
  <el-drawer v-model="visible" size="520px" :with-header="false" append-to-body>
    <div class="drawer-body" v-loading="workspace.detailLoading">
      <template v-if="detail">
        <div class="drawer-head">
          <div class="head-main">
            <div class="project-title">{{ detail.name }}</div>
            <div class="head-tags">
              <span class="type-dot" :style="{ background: detail.type.color || '#6b7280' }" />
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
          <el-button text circle @click="close"><el-icon><Close /></el-icon></el-button>
        </div>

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
            v-if="detail.permissions.canCreateMilestone"
            size="small"
            @click="workspace.openCreateMilestone(detail.id)"
          >
            新建节点
          </el-button>
          <el-button
            v-if="detail.permissions.canTransferOwner"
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
        </div>

        <div class="section">
          <div class="section-title">基本信息</div>
          <el-descriptions :column="2" size="small" border>
            <el-descriptions-item label="项目负责人">
              {{ detail.owner?.displayName || '-' }}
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
                <span>{{ member.displayName }}</span>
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
            <el-select
              v-model="newMemberId"
              filterable
              size="small"
              placeholder="选择用户"
              class="new-user"
            >
              <el-option
                v-for="user in memberCandidates"
                :key="user.id"
                :label="user.displayName"
                :value="user.id"
              />
            </el-select>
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
              <span class="ms-dot" :style="{ background: milestone.type.color || '#6b7280' }" />
              <span class="ms-name">{{ milestone.name }}</span>
              <span class="ms-date" :class="{ overdue: milestone.overdue }">{{ milestone.plannedDate }}</span>
              <el-tag size="small" :type="MILESTONE_STATUS_TAG[milestone.status]" effect="plain">
                {{ MILESTONE_STATUS_LABELS[milestone.status] }}
              </el-tag>
            </div>
          </div>
          <el-empty v-else description="暂无节点" :image-size="48" />
        </div>

        <el-dialog v-model="transferVisible" title="转让负责人" width="420px" append-to-body>
          <p class="transfer-hint">转让后原负责人将变为「管理者」。</p>
          <el-select v-model="transferUserId" filterable placeholder="选择新负责人" style="width: 100%">
            <el-option
              v-for="user in transferCandidates"
              :key="user.id"
              :label="user.displayName"
              :value="user.id"
            />
          </el-select>
          <template #footer>
            <el-button @click="transferVisible = false">取消</el-button>
            <el-button type="primary" :disabled="transferUserId == null" @click="transferOwner">
              确认转让
            </el-button>
          </template>
        </el-dialog>
      </template>

      <el-skeleton v-else :rows="10" animated />
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Close } from '@element-plus/icons-vue'
import { projectApi } from '@/api/projects'
import { templateApi } from '@/api/templates'
import { userApi } from '@/api/users'
import { ApiError, errorMessage } from '@/api/http'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import {
  MILESTONE_STATUS_LABELS,
  MILESTONE_STATUS_TAG,
  PROJECT_ROLE_LABELS,
  PROJECT_ROLE_OPTIONS,
  PROJECT_STATUS_LABELS,
  PROJECT_STATUS_TAG
} from '@/constants'
import type {
  ProjectMember,
  ProjectRole,
  Template,
  UserLookupItem
} from '@/types'

const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

const users = ref<UserLookupItem[]>([])
const templates = ref<Template[]>([])
const newMemberId = ref<number | null>(null)
const newMemberRole = ref<ProjectRole>('MEMBER')
const transferVisible = ref(false)
const transferUserId = ref<number | null>(null)

const visible = computed({
  get: () => workspace.drawer === 'project',
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const detail = computed(() => workspace.projectDetail)
const allRoleOptions = [
  { value: 'OWNER' as ProjectRole, label: PROJECT_ROLE_LABELS.OWNER },
  ...PROJECT_ROLE_OPTIONS
]

const memberCandidates = computed(() => {
  const existing = new Set(detail.value?.members.map((member) => member.userId) ?? [])
  return users.value.filter((user) => !existing.has(user.id))
})

const transferCandidates = computed(() =>
  users.value.filter((user) => user.id !== detail.value?.owner?.id))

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
    const [userList, templateList] = await Promise.all([
      userApi.lookup(),
      templateApi.published()
    ])
    users.value = userList
    templates.value = templateList
  } catch {
    // options are non-critical for viewing
  }
}

watch(() => workspace.drawer, (kind) => {
  if (kind === 'project') {
    newMemberId.value = null
    transferUserId.value = null
    void loadOptions()
  }
})

async function reload() {
  if (detail.value) {
    await workspace.refreshAfterProjectChange(detail.value.id)
  }
}

async function changeRole(member: ProjectMember, role: ProjectRole) {
  if (!detail.value) {
    return
  }
  try {
    const members = await projectApi.updateMember(detail.value.id, member.userId, role)
    if (workspace.projectDetail) {
      workspace.projectDetail.members = members
    }
    ElMessage.success('成员角色已更新')
  } catch (error) {
    ElMessage.error(errorMessage(error))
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
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function transferOwner() {
  if (!detail.value || transferUserId.value == null) {
    return
  }
  try {
    const updated = await projectApi.transferOwner(detail.value.id, transferUserId.value,
      detail.value.version)
    workspace.projectDetail = updated
    transferVisible.value = false
    ElMessage.success('负责人已转让')
    await workspace.refreshAfterProjectChange(updated.id)
  } catch (error) {
    if (error instanceof ApiError && error.code === 'VERSION_CONFLICT') {
      ElMessage.error('项目已被他人修改，请刷新后重试')
    } else {
      ElMessage.error(errorMessage(error))
    }
  }
}

async function archiveProject() {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm('归档后项目将从列表与时间轴中隐藏，确认归档？', '归档项目', {
      type: 'warning'
    })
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

function close() {
  workspace.closeDrawer()
}

void dictionaries
</script>

<style scoped lang="scss">
.drawer-body {
  padding: 0 4px 24px;
  min-height: 100%;
}

.drawer-head {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 4px 0 14px;
}

.head-main {
  flex: 1;
}

.project-title {
  font-size: 18px;
  font-weight: 700;
  color: #111827;
  line-height: 1.4;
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
  color: #6b7280;
}

.action-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 0 16px;
  border-bottom: 1px solid #f1f3f7;
}

.section {
  margin-top: 18px;
}

.section-title {
  font-size: 13px;
  font-weight: 700;
  color: #374151;
  margin-bottom: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-hint {
  font-size: 12px;
  font-weight: 400;
  color: #9ca3af;
}

.progress-row {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #6b7280;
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
  background: #f9fafb;
}

.member-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #111827;
}

.avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #e0e7ff;
  color: #4338ca;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
}

.username {
  font-size: 11px;
  color: #9ca3af;
}

.member-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.role-select {
  width: 100px;
}

.add-member {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}

.new-user {
  flex: 1;
}

.new-role {
  width: 110px;
}

.description {
  font-size: 13px;
  color: #4b5563;
  line-height: 1.7;
  white-space: pre-wrap;
  background: #f9fafb;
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
  border-bottom: 1px solid #f3f4f6;
  cursor: pointer;
  font-size: 12px;
}

.milestone-row:hover {
  background: #f8fafc;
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
  color: #6b7280;
}

.ms-date.overdue {
  color: #dc2626;
}

.transfer-hint {
  font-size: 13px;
  color: #6b7280;
  margin-top: 0;
}
</style>
