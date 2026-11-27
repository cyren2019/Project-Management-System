<template>
  <el-dialog
    v-model="visible"
    title="新建节点"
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
            <UserSelect
              v-model="form.ownerId"
              clearable
              placeholder="默认项目负责人"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="重要性">
            <el-rate v-model="form.importance" :max="5" show-score score-template="{value} 星" />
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
        创建节点
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { milestoneApi } from '@/api/milestones'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { ApiError, errorMessage } from '@/api/http'
import { todayString } from '@/utils/date'
import UserSelect from '@/components/common/UserSelect.vue'

const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

const formRef = ref<FormInstance>()
const saving = ref(false)

const visible = computed({
  get: () => workspace.milestoneDialogOpen,
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const form = reactive({
  name: '',
  typeCode: '',
  plannedDate: todayString(),
  importance: 3,
  ownerId: null as number | null,
  achievements: '',
  recentWork: '',
  nextPlan: ''
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入节点名称', trigger: 'blur' }],
  typeCode: [{ required: true, message: '请选择节点类型', trigger: 'change' }],
  plannedDate: [{ required: true, message: '请选择计划日期', trigger: 'change' }]
}

function resetForm() {
  form.name = ''
  form.typeCode = dictionaries.milestoneTypes[0]?.code ?? ''
  form.plannedDate = todayString()
  form.importance = 3
  form.ownerId = null
  form.achievements = ''
  form.recentWork = ''
  form.nextPlan = ''
  formRef.value?.clearValidate()
}

watch(() => workspace.milestoneDialogOpen, (open) => {
  if (open) {
    resetForm()
    void dictionaries.load()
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
    const saved = await milestoneApi.create(workspace.milestoneDialogProjectId, base)
    ElMessage.success('节点已创建')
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
