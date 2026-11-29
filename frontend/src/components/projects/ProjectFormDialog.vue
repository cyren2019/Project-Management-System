<template>
  <el-dialog
    v-model="visible"
    :title="isEdit ? '编辑项目' : '新建项目'"
    width="760px"
    append-to-body
    destroy-on-close
    :close-on-click-modal="false"
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-width="96px"
      label-position="right"
    >
      <el-row :gutter="16">
        <el-col :span="24">
          <el-form-item label="项目名称" prop="name">
            <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="请输入项目名称" />
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="项目类型" prop="typeCode">
            <el-select v-model="form.typeCode" placeholder="请选择类型" style="width: 100%">
              <el-option
                v-for="item in dictionaries.projectTypes"
                :key="item.code"
                :label="item.label"
                :value="item.code"
              />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="负责人" prop="ownerId">
            <UserSelect v-model="form.ownerId" :initial="initialOwner" placeholder="请选择负责人" />
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker
              v-model="form.startDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="开始日期"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="预计结束" prop="plannedEndDate">
            <el-date-picker
              v-model="form.plannedEndDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="预计结束日期"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="可见性">
            <el-radio-group v-model="form.visibility">
              <el-radio value="PUBLIC">公开</el-radio>
              <el-radio value="PRIVATE">私有</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>

        <el-col v-if="isEdit" :span="12">
          <el-form-item label="项目状态">
            <el-select
              v-model="form.status"
              style="width: 100%"
              :disabled="form.status === 'ARCHIVED' && !canArchive"
            >
              <el-option
                v-for="item in PROJECT_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
                :disabled="item.value === 'ARCHIVED' && !canArchive"
              />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="24">
          <el-form-item label="项目模板">
            <el-select v-model="form.templateId" placeholder="请选择模板" style="width: 100%">
              <el-option label="不适用模板" :value="NO_TEMPLATE" />
              <el-option
                v-for="template in templates"
                :key="template.id"
                :label="`${template.name} v${template.version}`"
                :value="template.id"
              />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="24">
          <el-form-item :label="t('project.tags')">
            <el-select
              v-model="form.tags"
              multiple
              filterable
              allow-create
              default-first-option
              :reserve-keyword="false"
              :placeholder="t('project.tagsPlaceholder')"
              style="width: 100%"
            />
            <div class="field-help">{{ t('project.tagsHint', { max: 10, length: 20 }) }}</div>
          </el-form-item>
        </el-col>

        <el-col :span="24">
          <el-form-item label="项目描述">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="3"
              maxlength="5000"
              show-word-limit
              placeholder="项目背景、目标等"
            />
          </el-form-item>
        </el-col>
      </el-row>

      <div v-if="templateFields.length" class="custom-section">
        <div class="section-title">
          自定义字段
          <span class="section-hint">来自模板 {{ selectedTemplateName }}</span>
        </div>
        <el-row :gutter="16">
          <el-col v-for="field in templateFields" :key="field.fieldKey" :span="12">
            <el-form-item :label="field.label" :required="field.required">
              <el-input
                v-if="field.fieldType === 'TEXT'"
                v-model="form.customValues[field.fieldKey]"
                :placeholder="field.helpText || ''"
              />
              <el-input
                v-else-if="field.fieldType === 'TEXTAREA'"
                v-model="form.customValues[field.fieldKey]"
                type="textarea"
                :rows="3"
                :placeholder="field.helpText || ''"
              />
              <el-input-number
                v-else-if="field.fieldType === 'NUMBER'"
                v-model="form.customValues[field.fieldKey]"
                :controls="false"
                style="width: 100%"
              />
              <el-date-picker
                v-else-if="field.fieldType === 'DATE'"
                v-model="form.customValues[field.fieldKey]"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
              <el-select
                v-else-if="field.fieldType === 'SELECT'"
                v-model="form.customValues[field.fieldKey]"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="option in field.options"
                  :key="option"
                  :label="option"
                  :value="option"
                />
              </el-select>
              <el-select
                v-else-if="field.fieldType === 'MULTI_SELECT'"
                v-model="form.customValues[field.fieldKey]"
                multiple
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="option in field.options"
                  :key="option"
                  :label="option"
                  :value="option"
                />
              </el-select>
              <UserSelect
                v-else-if="field.fieldType === 'USER'"
                v-model="form.customValues[field.fieldKey]"
                clearable
              />
              <div v-if="field.helpText" class="field-help">{{ field.helpText }}</div>
            </el-form-item>
          </el-col>
        </el-row>
      </div>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ isEdit ? '保存' : '创建项目' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { projectApi } from '@/api/projects'
import { templateApi } from '@/api/templates'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { useAuthStore } from '@/stores/auth'
import { errorMessage, ApiError } from '@/api/http'
import { addDays, parseDate, todayString } from '@/utils/date'
import { PROJECT_STATUS_OPTIONS } from '@/constants'
import UserSelect from '@/components/common/UserSelect.vue'
import type {
  ProjectDetail,
  ProjectStatus,
  ProjectVisibility,
  Template,
  TemplateField
} from '@/types'

const NO_TEMPLATE = 0

const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()
const auth = useAuthStore()
const { t } = useI18n()

const formRef = ref<FormInstance>()
const templates = ref<Template[]>([])
const saving = ref(false)
const nameConflict = ref('')

const initialOwner = computed(() => {
  const editing = workspace.editingProject
  if (editing?.owner) {
    return { id: editing.owner.id, displayName: editing.owner.displayName }
  }
  if (!editing && auth.user) {
    return { id: auth.user.id, displayName: auth.user.displayName }
  }
  return null
})

const visible = computed({
  get: () => workspace.projectDialogOpen,
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const isEdit = computed(() => workspace.editingProject !== null)
const canArchive = computed(() => workspace.editingProject?.permissions.canArchive ?? false)

const form = reactive({
  name: '',
  description: '',
  typeCode: '',
  ownerId: null as number | null,
  startDate: todayString(),
  plannedEndDate: addDays(todayString(), 30),
  visibility: 'PUBLIC' as ProjectVisibility,
  status: 'NOT_STARTED' as ProjectStatus,
  templateId: NO_TEMPLATE,
  tags: [] as string[],
  customValues: {} as Record<string, any>
})

const rules: FormRules = {
  name: [
    { required: true, message: '请输入项目名称', trigger: 'blur' },
    {
      validator: (_rule, _value, callback) => {
        if (nameConflict.value) {
          callback(new Error(nameConflict.value))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  typeCode: [{ required: true, message: '请选择项目类型', trigger: 'change' }],
  ownerId: [{ required: true, message: '请选择负责人', trigger: 'change' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  plannedEndDate: [
    { required: true, message: '请选择预计结束日期', trigger: 'change' },
    {
      validator: (_rule, value: string, callback) => {
        if (value && form.startDate && parseDate(value).isBefore(parseDate(form.startDate))) {
          callback(new Error('预计结束日期不能早于开始日期'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

const templateFields = computed<TemplateField[]>(() => {
  const template = templates.value.find((item) => item.id === form.templateId)
  return template?.fields ?? []
})

const selectedTemplateName = computed(() => {
  const template = templates.value.find((item) => item.id === form.templateId)
  return template ? `${template.name} v${template.version}` : ''
})

function resetForm(project: ProjectDetail | null) {
  nameConflict.value = ''
  if (project) {
    form.name = project.name
    form.description = project.description ?? ''
    form.typeCode = project.type.code
    form.ownerId = project.owner?.id ?? null
    form.startDate = project.startDate
    form.plannedEndDate = project.plannedEndDate
    form.visibility = project.visibility
    form.status = project.status
    form.templateId = project.templateId ?? NO_TEMPLATE
    form.tags = [...(project.tags ?? [])]
    form.customValues = { ...(project.customValues ?? {}) }
  } else {
    form.name = ''
    form.description = ''
    form.typeCode = ''
    form.ownerId = auth.user?.id ?? null
    form.startDate = todayString()
    form.plannedEndDate = addDays(todayString(), 30)
    form.visibility = 'PUBLIC'
    form.status = 'NOT_STARTED'
    form.templateId = NO_TEMPLATE
    form.tags = []
    form.customValues = {}
  }
  formRef.value?.clearValidate()
}

async function loadOptions() {
  try {
    templates.value = await templateApi.published()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

watch(() => workspace.projectDialogOpen, (open) => {
  if (open) {
    resetForm(workspace.editingProject)
    void dictionaries.load()
    void loadOptions()
  }
}, { immediate: true })

watch(() => form.name, () => {
  if (nameConflict.value) {
    nameConflict.value = ''
    formRef.value?.clearValidate('name')
  }
})

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || form.ownerId == null) {
    return
  }
  saving.value = true
  const wasEdit = workspace.editingProject !== null
  try {
    const base = {
      name: form.name.trim(),
      description: form.description || null,
      typeCode: form.typeCode,
      visibility: form.visibility,
      ownerId: form.ownerId,
      startDate: form.startDate,
      plannedEndDate: form.plannedEndDate,
      templateId: form.templateId === NO_TEMPLATE ? null : form.templateId,
      tags: form.tags,
      customValues: form.templateId === NO_TEMPLATE ? {} : form.customValues
    }
    let saved: ProjectDetail
    if (workspace.editingProject) {
      saved = await projectApi.update(workspace.editingProject.id, {
        ...base,
        status: form.status,
        version: workspace.editingProject.version
      })
    } else {
      saved = await projectApi.create(base)
    }
    ElMessage.success(wasEdit ? '项目已保存' : '项目已创建')
    close()
    await workspace.refreshAfterProjectChange(saved.id)
    if (!wasEdit) {
      await workspace.selectProject(saved.id)
    }
  } catch (error) {
    if (error instanceof ApiError && error.code === 'DUPLICATE') {
      nameConflict.value = error.message
      formRef.value?.validateField('name').catch(() => undefined)
      ElMessage.warning(error.message)
    } else if (error instanceof ApiError && error.code === 'VERSION_CONFLICT') {
      ElMessage.error('项目已被他人修改，请关闭后刷新重试')
    } else {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    saving.value = false
  }
}

function close() {
  workspace.closeProjectDialog()
}
</script>

<style scoped lang="scss">
.custom-section {
  border-top: 1px dashed var(--pms-border);
  margin-top: 4px;
  padding-top: 14px;
}

.section-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text);
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--pms-muted-light);
}

.field-help {
  width: 100%;
  font-size: 11px;
  color: var(--pms-muted-light);
  line-height: 1.4;
}
</style>
