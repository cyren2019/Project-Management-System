<template>
  <el-drawer v-model="visible" size="560px" :with-header="false" append-to-body>
    <div class="drawer-body" v-loading="workspace.detailLoading">
      <template v-if="detail">
        <div class="drawer-head">
          <div class="head-main">
            <div class="ms-title">
              {{ detail.name }}
              <el-tag size="small" :type="MILESTONE_STATUS_TAG[detail.status]">
                {{ MILESTONE_STATUS_LABELS[detail.status] }}
              </el-tag>
              <el-tag v-if="detail.overdue" size="small" type="danger" effect="plain">逾期</el-tag>
            </div>
            <div class="ms-sub">
              <span class="type-dot" :style="{ background: detail.type.color || '#6b7280' }" />
              <span>{{ detail.type.label }}</span>
              <span class="divider">·</span>
              <a class="project-link" @click="openProject">{{ detail.project.name }}</a>
            </div>
          </div>
          <el-button text circle @click="close"><el-icon><Close /></el-icon></el-button>
        </div>

        <div v-if="editing" class="action-bar">
          <el-button type="primary" size="small" :loading="saving" @click="saveEdit">保存</el-button>
          <el-button size="small" @click="editing = false">取消</el-button>
        </div>

        <template v-if="!editing">
          <div class="section">
            <el-descriptions :column="2" size="small" border>
              <el-descriptions-item label="计划日期">{{ detail.plannedDate }}</el-descriptions-item>
              <el-descriptions-item label="完成日期">{{ detail.completedDate || '-' }}</el-descriptions-item>
              <el-descriptions-item label="负责人">
                {{ detail.owner?.displayName || '未指定' }}
              </el-descriptions-item>
              <el-descriptions-item label="重要性">
                <el-rate :model-value="detail.importance" disabled />
              </el-descriptions-item>
              <el-descriptions-item label="创建人">{{ detail.createdBy?.displayName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
            </el-descriptions>
          </div>

          <div class="section">
            <div class="section-title">达成成果</div>
            <div class="report-text">{{ detail.achievements || '暂无内容' }}</div>
          </div>
          <div class="section">
            <div class="section-title">近期工作</div>
            <div class="report-text">{{ detail.recentWork || '暂无内容' }}</div>
          </div>
          <div class="section">
            <div class="section-title">下一步计划</div>
            <div class="report-text">{{ detail.nextPlan || '暂无内容' }}</div>
          </div>
        </template>

        <template v-else>
          <div class="section">
            <el-form :model="form" label-width="84px" size="small">
              <el-form-item label="节点名称">
                <el-input v-model="form.name" :disabled="!detail.permissions.canEdit" maxlength="100" />
              </el-form-item>
              <el-row :gutter="12">
                <el-col :span="12">
                  <el-form-item label="类型">
                    <el-select
                      v-model="form.typeCode"
                      :disabled="!detail.permissions.canEdit"
                      style="width: 100%"
                    >
                      <el-option
                        v-for="item in dictionaries.milestoneTypes"
                        :key="item.code"
                        :label="item.label"
                        :value="item.code"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="计划日期">
                    <el-date-picker
                      v-model="form.plannedDate"
                      type="date"
                      value-format="YYYY-MM-DD"
                      :disabled="!detail.permissions.canEdit"
                      style="width: 100%"
                    />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="负责人">
                    <el-select
                      v-model="form.ownerId"
                      filterable
                      clearable
                      :disabled="!detail.permissions.canEdit"
                      placeholder="默认项目负责人"
                      style="width: 100%"
                    >
                      <el-option
                        v-for="user in users"
                        :key="user.id"
                        :label="user.displayName"
                        :value="user.id"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="重要性">
                    <el-rate v-model="form.importance" :max="5" :disabled="!detail.permissions.canEdit" />
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item label="达成成果">
                <el-input v-model="form.achievements" type="textarea" :rows="3" />
              </el-form-item>
              <el-form-item label="近期工作">
                <el-input v-model="form.recentWork" type="textarea" :rows="3" />
              </el-form-item>
              <el-form-item label="下一步计划">
                <el-input v-model="form.nextPlan" type="textarea" :rows="3" />
              </el-form-item>
            </el-form>
          </div>
        </template>

        <div class="section">
          <div class="section-title">
            附件 ({{ detail.attachments.length }})
            <span v-if="uploading" class="upload-status">上传中 {{ uploadProgress }}%</span>
            <el-button
              v-if="detail.permissions.canUpload"
              size="small"
              text
              type="primary"
              :loading="uploading"
              class="upload-btn"
              @click="triggerUpload"
            >
              上传附件
            </el-button>
          </div>
          <input ref="fileInput" type="file" class="hidden-input" @change="onFileChange" />

          <div v-if="detail.attachments.length" class="attachment-list">
            <div v-for="attachment in detail.attachments" :key="attachment.id" class="attachment-row">
              <el-icon class="file-icon"><Document /></el-icon>
              <div class="file-main">
                <div class="file-name" :title="attachment.fileName">{{ attachment.fileName }}</div>
                <div class="file-meta">
                  {{ formatSize(attachment.sizeBytes) }}
                  · {{ attachment.uploadedBy?.displayName || '-' }}
                  · {{ formatDateTime(attachment.createdAt) }}
                </div>
              </div>
              <el-button text size="small" @click="download(attachment)">下载</el-button>
              <el-button
                v-if="detail.permissions.canUpload"
                text
                size="small"
                type="danger"
                @click="removeAttachment(attachment)"
              >
                删除
              </el-button>
            </div>
          </div>
          <el-empty v-else description="暂无附件" :image-size="48" />
        </div>

        <div v-if="!editing" class="drawer-footer">
          <el-button
            v-if="detail.permissions.canReport"
            type="primary"
            @click="startEdit"
          >
            编辑节点
          </el-button>
          <el-button
            v-if="detail.permissions.canUpload"
            @click="triggerUpload"
          >
            上传附件
          </el-button>
          <el-button
            v-if="detail.permissions.canMarkDone && detail.status === 'PENDING'"
            type="success"
            plain
            @click="changeStatus('DONE')"
          >
            标记完成
          </el-button>
          <el-button
            v-if="detail.permissions.canMarkDone && detail.status === 'DONE'"
            plain
            @click="changeStatus('PENDING')"
          >
            重新打开
          </el-button>
          <el-button
            v-if="detail.permissions.canMarkDone && detail.status === 'CANCELED'"
            plain
            @click="changeStatus('PENDING')"
          >
            恢复节点
          </el-button>
          <el-button
            v-if="detail.permissions.canEdit && detail.status !== 'CANCELED'"
            text
            type="warning"
            @click="changeStatus('CANCELED')"
          >
            取消节点
          </el-button>
          <el-button
            v-if="detail.permissions.canDelete"
            text
            type="danger"
            @click="removeMilestone"
          >
            删除节点
          </el-button>
        </div>
      </template>

      <el-skeleton v-else :rows="10" animated />
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Close, Document } from '@element-plus/icons-vue'
import { milestoneApi } from '@/api/milestones'
import { attachmentApi } from '@/api/attachments'
import { userApi } from '@/api/users'
import { ApiError, errorMessage } from '@/api/http'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import {
  MILESTONE_STATUS_LABELS,
  MILESTONE_STATUS_TAG
} from '@/constants'
import type { AttachmentItem, MilestoneStatus, UserLookupItem } from '@/types'

const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

const editing = ref(false)
const saving = ref(false)
const uploading = ref(false)
const uploadProgress = ref(0)
const fileInput = ref<HTMLInputElement | null>(null)
const users = ref<UserLookupItem[]>([])

const form = reactive({
  name: '',
  typeCode: '',
  plannedDate: '',
  importance: 3,
  ownerId: null as number | null,
  achievements: '',
  recentWork: '',
  nextPlan: ''
})

const visible = computed({
  get: () => workspace.drawer === 'milestone',
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const detail = computed(() => workspace.milestoneDetail)

function resetForm() {
  const current = detail.value
  if (!current) {
    return
  }
  form.name = current.name
  form.typeCode = current.type.code
  form.plannedDate = current.plannedDate
  form.importance = current.importance
  form.ownerId = current.owner?.id ?? null
  form.achievements = current.achievements ?? ''
  form.recentWork = current.recentWork ?? ''
  form.nextPlan = current.nextPlan ?? ''
}

watch(() => workspace.milestoneDetail, () => {
  editing.value = false
  resetForm()
})

watch(() => workspace.drawer, (kind) => {
  if (kind === 'milestone') {
    resetForm()
    void dictionaries.load()
    void userApi.lookup().then((list) => {
      users.value = list
    }).catch(() => undefined)
  }
})

function startEdit() {
  resetForm()
  editing.value = true
}

async function saveEdit() {
  if (!detail.value) {
    return
  }
  if (!form.name.trim() || !form.plannedDate) {
    ElMessage.warning('节点名称与计划日期不能为空')
    return
  }
  saving.value = true
  try {
    const updated = await milestoneApi.update(detail.value.id, {
      name: form.name.trim(),
      typeCode: form.typeCode,
      plannedDate: form.plannedDate,
      importance: form.importance,
      ownerId: form.ownerId,
      achievements: form.achievements || null,
      recentWork: form.recentWork || null,
      nextPlan: form.nextPlan || null,
      version: detail.value.version
    })
    workspace.milestoneDetail = updated
    editing.value = false
    ElMessage.success('节点已保存')
    await workspace.refreshAfterMilestoneChange(updated.id)
  } catch (error) {
    if (error instanceof ApiError && error.code === 'VERSION_CONFLICT') {
      ElMessage.error('节点已被他人修改，请刷新后重试')
    } else {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    saving.value = false
  }
}

function statusMessage(next: MilestoneStatus, previous: MilestoneStatus) {
  if (next === 'DONE') {
    return '节点已完成'
  }
  if (next === 'CANCELED') {
    return '节点已取消'
  }
  return previous === 'CANCELED' ? '节点已恢复' : '节点已重新打开'
}

async function changeStatus(status: MilestoneStatus) {
  if (!detail.value) {
    return
  }
  const previous = detail.value.status
  try {
    const updated = await milestoneApi.patchStatus(detail.value.id, status, detail.value.version)
    workspace.milestoneDetail = updated
    ElMessage.success(statusMessage(status, previous))
    await workspace.refreshAfterMilestoneChange(updated.id)
  } catch (error) {
    if (error instanceof ApiError && error.code === 'VERSION_CONFLICT') {
      ElMessage.error('节点已被他人修改，请刷新后重试')
    } else {
      ElMessage.error(errorMessage(error))
    }
  }
}

async function removeMilestone() {
  if (!detail.value) {
    return
  }
  const projectId = detail.value.project.id
  try {
    await ElMessageBox.confirm('删除节点将同时删除其附件，且不可恢复，确认删除？', '删除节点', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await milestoneApi.remove(detail.value.id)
    ElMessage.success('节点已删除')
    await workspace.refreshAfterMilestoneDelete(projectId)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function triggerUpload() {
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file || !detail.value) {
    return
  }
  if (file.size > 50 * 1024 * 1024) {
    ElMessage.error('单个文件不能超过 50MB')
    return
  }
  uploading.value = true
  uploadProgress.value = 0
  try {
    await attachmentApi.upload(detail.value.id, file, (percent) => {
      uploadProgress.value = percent
    })
    ElMessage.success('附件已上传')
    await workspace.loadMilestoneDetail(detail.value.id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    uploading.value = false
  }
}

async function removeAttachment(attachment: AttachmentItem) {
  try {
    await ElMessageBox.confirm(`确认删除附件「${attachment.fileName}」？`, '删除附件', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await attachmentApi.remove(attachment.id)
    ElMessage.success('附件已删除')
    if (detail.value) {
      await workspace.loadMilestoneDetail(detail.value.id)
    }
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function download(attachment: AttachmentItem) {
  try {
    await attachmentApi.download(attachment.id, attachment.fileName)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function openProject() {
  if (detail.value) {
    void workspace.openProjectDrawer(detail.value.project.id)
  }
}

function formatSize(bytes: number): string {
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

function formatDateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function close() {
  workspace.closeDrawer()
}
</script>

<style scoped lang="scss">
.drawer-body {
  padding: 0 4px 24px;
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

.ms-title {
  font-size: 18px;
  font-weight: 700;
  color: #111827;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.ms-sub {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #6b7280;
}

.type-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.divider {
  color: #d1d5db;
}

.project-link {
  color: #4f46e5;
  cursor: pointer;
}

.project-link:hover {
  text-decoration: underline;
}

.action-bar {
  display: flex;
  gap: 8px;
  padding: 10px 0 16px;
  border-bottom: 1px solid #f1f3f7;
  flex-wrap: wrap;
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

.upload-status {
  font-size: 11px;
  font-weight: 400;
  color: #6366f1;
}

.upload-btn {
  margin-left: auto;
}

.report-text {
  font-size: 13px;
  line-height: 1.75;
  color: #4b5563;
  white-space: pre-wrap;
  background: #f9fafb;
  border-radius: 8px;
  padding: 10px 12px;
  min-height: 32px;
}

.hidden-input {
  display: none;
}

.attachment-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.attachment-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border: 1px solid #eef1f6;
  border-radius: 8px;
}

.file-icon {
  color: #6366f1;
}

.file-main {
  flex: 1;
  min-width: 0;
}

.file-name {
  font-size: 13px;
  color: #111827;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta {
  font-size: 11px;
  color: #9ca3af;
  margin-top: 2px;
}

.drawer-footer {
  position: sticky;
  bottom: -20px;
  margin: 22px -20px -20px;
  padding: 12px 20px;
  background: #fff;
  border-top: 1px solid var(--pms-border);
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  z-index: 4;
}

:deep(.el-rate) {
  height: 22px;
}
</style>
