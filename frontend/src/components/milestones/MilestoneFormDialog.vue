<template>
  <el-dialog
    v-model="visible"
    :title="isEdit ? '编辑节点' : '新建节点'"
    width="640px"
    append-to-body
    destroy-on-close
    :close-on-click-modal="false"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
      <el-form-item label="节点名称" prop="name">
        <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="例如：第一批汇报" />
      </el-form-item>

      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="节点类型" prop="typeCode">
            <el-select v-model="form.typeCode" placeholder="请选择类型" style="width: 100%">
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
          <el-form-item label="计划日期" prop="plannedDate">
            <el-date-picker
              v-model="form.plannedDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="计划日期"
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
            <el-rate v-model="form.importance" :max="5" show-score score-template="{value} 星" />
          </el-form-item>
        </el-col>

        <el-col v-if="isEdit" :span="12">
          <el-form-item label="节点状态">
            <el-select v-model="form.status" style="width: 100%">
              <el-option
                v-for="item in MILESTONE_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col v-if="isEdit && form.status === 'DONE'" :span="12">
          <el-form-item label="完成日期">
            <el-date-picker
              v-model="form.completedDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item label="达成成果">
        <el-input v-model="form.achievements" type="textarea" :rows="3" maxlength="20000" />
      </el-form-item>
      <el-form-item label="近期工作">
        <el-input v-model="form.recentWork" type="textarea" :rows="3" maxlength="20000" />
      </el-form-item>
      <el-form-item label="下一步计划">
        <el-input v-model="form.nextPlan" type="textarea" :rows="3" maxlength="20000" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ isEdit ? '保存' : '创建节点' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { milestoneApi } from '@/api/milestones'
import { userApi } from '@/api/users'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { ApiError, errorMessage } from '@/api/http'
import { todayString } from '@/utils/date'
import { MILESTONE_STATUS_OPTIONS } from '@/constants'
import type { MilestoneDetail, MilestoneStatus, UserLookupItem } from '@/types'

const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

const formRef = ref<FormInstance>()
const users = ref<UserLookupItem[]>([])
const saving = ref(false)

const visible = computed({
  get: () => workspace.milestoneDialogOpen,
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const isEdit = computed(() => workspace.milestoneDialogEdit !== null)

const form = reactive({
  name: '',
  typeCode: '',
  plannedDate: todayString(),
  importance: 3,
  ownerId: null as number | null,
  status: 'PENDING' as MilestoneStatus,
  completedDate: null as string | null,
  achievements: '',
  recentWork: '',
  nextPlan: ''
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入节点名称', trigger: 'blur' }],
  typeCode: [{ required: true, message: '请选择节点类型', trigger: 'change' }],
  plannedDate: [{ required: true, message: '请选择计划日期', trigger: 'change' }]
}

function resetForm(milestone: MilestoneDetail | null) {
  if (milestone) {
    form.name = milestone.name
    form.typeCode = milestone.type.code
    form.plannedDate = milestone.plannedDate
    form.importance = milestone.importance
    form.ownerId = milestone.owner?.id ?? null
    form.status = milestone.status
    form.completedDate = milestone.completedDate ?? null
    form.achievements = milestone.achievements ?? ''
    form.recentWork = milestone.recentWork ?? ''
    form.nextPlan = milestone.nextPlan ?? ''
  } else {
    form.name = ''
    form.typeCode = dictionaries.milestoneTypes[0]?.code ?? ''
    form.plannedDate = todayString()
    form.importance = 3
    form.ownerId = null
    form.status = 'PENDING'
    form.completedDate = null
    form.achievements = ''
    form.recentWork = ''
    form.nextPlan = ''
  }
  formRef.value?.clearValidate()
}

async function loadUsers() {
  try {
    users.value = await userApi.lookup()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

watch(() => workspace.milestoneDialogOpen, (open) => {
  if (open) {
    resetForm(workspace.milestoneDialogEdit)
    void dictionaries.load()
    void loadUsers()
  }
}, { immediate: true })

async function submit() {
  if (!formRef.value || workspace.milestoneDialogProjectId == null) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  const wasEdit = workspace.milestoneDialogEdit !== null
  try {
    const base = {
      name: form.name.trim(),
      typeCode: form.typeCode,
      plannedDate: form.plannedDate,
      importance: form.importance,
      ownerId: form.ownerId,
      achievements: form.achievements || null,
      recentWork: form.recentWork || null,
      nextPlan: form.nextPlan || null
    }
    let saved: MilestoneDetail
    if (workspace.milestoneDialogEdit) {
      saved = await milestoneApi.update(workspace.milestoneDialogEdit.id, {
        ...base,
        status: form.status,
        completedDate: form.completedDate,
        version: workspace.milestoneDialogEdit.version
      })
    } else {
      saved = await milestoneApi.create(workspace.milestoneDialogProjectId, base)
    }
    ElMessage.success(wasEdit ? '节点已保存' : '节点已创建')
    close()
    await workspace.refreshAfterMilestoneChange(saved.id)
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

function close() {
  workspace.closeMilestoneDialog()
}
</script>
