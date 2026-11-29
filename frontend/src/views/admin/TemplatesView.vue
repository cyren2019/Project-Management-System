<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="page-title">模板与自定义字段</div>
        <div class="page-sub">模板发布后不可修改，编辑已发布模板需先克隆新版本</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="nameDialogOpen = true">新建模板</el-button>
    </div>

    <el-table :data="templates" v-loading="loading" size="small" border>
      <el-table-column prop="name" label="模板名称" min-width="200" />
      <el-table-column prop="version" label="版本" width="80">
        <template #default="{ row }">v{{ row.version }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'PUBLISHED' ? 'success' : 'warning'">
            {{ row.status === 'PUBLISHED' ? '已发布' : '草稿' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="fieldCount" label="字段数" width="90" />
      <el-table-column label="发布时间" width="160">
        <template #default="{ row }">{{ formatDateTime(row.publishedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="340" fixed="right">
        <template #default="{ row }">
          <el-button
            text
            size="small"
            :disabled="row.status === 'PUBLISHED'"
            @click="openEditor(row.id, false)"
          >
            编辑
          </el-button>
          <el-button text size="small" @click="openEditor(row.id, true)">查看</el-button>
          <el-button text size="small" @click="cloneTemplate(row)">克隆</el-button>
          <el-button
            text
            size="small"
            type="primary"
            :disabled="row.status !== 'DRAFT'"
            @click="publishTemplate(row)"
          >
            发布
          </el-button>
          <el-button text size="small" type="danger" @click="deleteTemplate(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="nameDialogOpen" title="新建模板" width="420px">
      <el-input v-model="newName" maxlength="100" placeholder="模板名称，例如：研发项目模板" />
      <template #footer>
        <el-button @click="nameDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createTemplate">创建</el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="editorOpen"
      :title="editorReadOnly ? '查看模板' : '编辑模板'"
      size="920px"
      append-to-body
    >
      <div v-if="editorTemplate" class="editor">
        <div class="editor-head">
          <div class="editor-meta">
            <el-tag size="small" :type="editorTemplate.status === 'PUBLISHED' ? 'success' : 'warning'">
              {{ editorTemplate.status === 'PUBLISHED' ? '已发布' : '草稿' }}
            </el-tag>
            <span>v{{ editorTemplate.version }}</span>
            <span v-if="editorReadOnly" class="readonly-hint">已发布模板只读</span>
          </div>
          <el-input
            v-model="editorName"
            class="name-input"
            maxlength="100"
            :disabled="editorReadOnly"
          />
        </div>

        <el-table :data="draftFields" size="small" border class="field-table">
          <el-table-column label="#" width="50">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="字段键" width="140">
            <template #default="{ row }">
              <el-input v-model="row.fieldKey" size="small" :disabled="editorReadOnly" />
            </template>
          </el-table-column>
          <el-table-column label="名称" width="150">
            <template #default="{ row }">
              <el-input v-model="row.label" size="small" :disabled="editorReadOnly" />
            </template>
          </el-table-column>
          <el-table-column label="类型" width="130">
            <template #default="{ row }">
              <el-select v-model="row.fieldType" size="small" :disabled="editorReadOnly">
                <el-option
                  v-for="item in FIELD_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="必填" width="68" align="center">
            <template #default="{ row }">
              <el-switch v-model="row.required" :disabled="editorReadOnly" />
            </template>
          </el-table-column>
          <el-table-column label="选项（逗号分隔）" min-width="180">
            <template #default="{ row }">
              <el-input
                v-model="row.optionsText"
                size="small"
                :disabled="editorReadOnly || !isSelectType(row.fieldType)"
                :placeholder="isSelectType(row.fieldType) ? '选项A, 选项B' : '仅选择类字段'"
              />
            </template>
          </el-table-column>
          <el-table-column label="帮助说明" min-width="140">
            <template #default="{ row }">
              <el-input v-model="row.helpText" size="small" :disabled="editorReadOnly" />
            </template>
          </el-table-column>
          <el-table-column v-if="!editorReadOnly" label="操作" width="120">
            <template #default="{ $index }">
              <el-button text size="small" :disabled="$index === 0" @click="moveField($index, -1)">
                上移
              </el-button>
              <el-button
                text
                size="small"
                :disabled="$index === draftFields.length - 1"
                @click="moveField($index, 1)"
              >
                下移
              </el-button>
              <el-button text size="small" type="danger" @click="removeField($index)">
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div v-if="!editorReadOnly" class="editor-actions">
          <el-button :icon="Plus" @click="addField">添加字段</el-button>
          <el-button type="primary" :loading="saving" @click="saveDraft">保存草稿</el-button>
          <el-button type="success" :loading="saving" @click="saveAndPublish">发布</el-button>
        </div>
        <div v-else class="editor-actions">
          <el-alert
            type="info"
            :closable="false"
            show-icon
            title="已发布模板不可修改。如需调整，请关闭后点击「克隆」创建新版本。"
          />
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { templateApi } from '@/api/templates'
import { errorMessage } from '@/api/http'
import { FIELD_TYPE_OPTIONS } from '@/constants'
import type { FieldType, Template, TemplateField } from '@/types'

interface EditorField {
  localKey: string
  fieldKey: string
  label: string
  fieldType: FieldType
  required: boolean
  optionsText: string
  helpText: string
}

const templates = ref<Template[]>([])
const loading = ref(false)

const nameDialogOpen = ref(false)
const newName = ref('')
const creating = ref(false)

const editorOpen = ref(false)
const editorReadOnly = ref(false)
const editorTemplate = ref<Template | null>(null)
const editorName = ref('')
const draftFields = ref<EditorField[]>([])
const saving = ref(false)

let localKeySeed = 0

function nextKey(): string {
  localKeySeed += 1
  return `field_${Date.now()}_${localKeySeed}`
}

async function load() {
  loading.value = true
  try {
    templates.value = await templateApi.adminList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function createTemplate() {
  if (!newName.value.trim()) {
    ElMessage.warning('请输入模板名称')
    return
  }
  creating.value = true
  try {
    const created = await templateApi.create({ name: newName.value.trim(), fields: [] })
    nameDialogOpen.value = false
    newName.value = ''
    await load()
    await openEditor(created.id, false)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    creating.value = false
  }
}

async function openEditor(id: number, readOnly: boolean) {
  try {
    const template = await templateApi.get(id)
    editorTemplate.value = template
    editorReadOnly.value = readOnly || template.status === 'PUBLISHED'
    editorName.value = template.name
    draftFields.value = (template.fields ?? []).map((field) => toEditorField(field))
    editorOpen.value = true
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function toEditorField(field: TemplateField): EditorField {
  return {
    localKey: nextKey(),
    fieldKey: field.fieldKey,
    label: field.label,
    fieldType: field.fieldType,
    required: !!field.required,
    optionsText: (field.options ?? []).join(', '),
    helpText: field.helpText ?? ''
  }
}

function isSelectType(type: FieldType): boolean {
  return type === 'SELECT' || type === 'MULTI_SELECT'
}

function addField() {
  draftFields.value.push({
    localKey: nextKey(),
    fieldKey: `field_${draftFields.value.length + 1}`,
    label: '',
    fieldType: 'TEXT',
    required: false,
    optionsText: '',
    helpText: ''
  })
}

function removeField(index: number) {
  draftFields.value.splice(index, 1)
}

function moveField(index: number, direction: number) {
  const target = index + direction
  if (target < 0 || target >= draftFields.value.length) {
    return
  }
  const list = draftFields.value
  const [item] = list.splice(index, 1)
  list.splice(target, 0, item)
}

function splitOptions(text: string): string[] {
  const values = text.split(/[,，、]/).map((item) => item.trim()).filter(Boolean)
  return Array.from(new Set(values))
}

function validate(): boolean {
  if (!editorName.value.trim()) {
    ElMessage.warning('模板名称不能为空')
    return false
  }
  const keys = new Set<string>()
  for (const field of draftFields.value) {
    if (!/^[a-zA-Z][a-zA-Z0-9_]{0,49}$/.test(field.fieldKey)) {
      ElMessage.warning(`字段键不合法：${field.fieldKey}`)
      return false
    }
    if (keys.has(field.fieldKey)) {
      ElMessage.warning(`字段键重复：${field.fieldKey}`)
      return false
    }
    keys.add(field.fieldKey)
    if (!field.label.trim()) {
      ElMessage.warning('字段名称不能为空')
      return false
    }
    if (isSelectType(field.fieldType) && splitOptions(field.optionsText).length === 0) {
      ElMessage.warning(`选择类字段需配置选项：${field.label}`)
      return false
    }
  }
  return true
}

async function persist() {
  if (!editorTemplate.value || editorReadOnly.value) {
    return null
  }
  const payload = {
    name: editorName.value.trim(),
    fields: draftFields.value.map((field, index) => ({
      fieldKey: field.fieldKey.trim(),
      label: field.label.trim(),
      fieldType: field.fieldType,
      required: field.required,
      options: isSelectType(field.fieldType) ? splitOptions(field.optionsText) : [],
      helpText: field.helpText || null,
      sortOrder: index
    }))
  }
  const updated = await templateApi.update(editorTemplate.value.id, payload)
  editorTemplate.value = updated
  return updated
}

async function saveDraft() {
  if (!validate()) {
    return
  }
  saving.value = true
  try {
    await persist()
    ElMessage.success('草稿已保存')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function saveAndPublish() {
  if (!validate()) {
    return
  }
  saving.value = true
  try {
    await persist()
    if (!editorTemplate.value) {
      return
    }
    await templateApi.publish(editorTemplate.value.id)
    ElMessage.success('模板已发布')
    editorOpen.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function publishTemplate(template: Template) {
  try {
    await ElMessageBox.confirm('发布后模板不可再修改，确认发布？', '发布模板', { type: 'warning' })
  } catch {
    return
  }
  try {
    await templateApi.publish(template.id)
    ElMessage.success('模板已发布')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function deleteTemplate(template: Template) {
  try {
    await ElMessageBox.confirm(
      `删除后不可恢复；已被项目使用的模板无法删除。确认删除「${template.name} v${template.version}」？`,
      '删除模板',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await templateApi.remove(template.id)
    if (editorTemplate.value?.id === template.id) {
      editorOpen.value = false
      editorTemplate.value = null
    }
    ElMessage.success('模板已删除')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function cloneTemplate(template: Template) {
  try {
    const cloned = await templateApi.clone(template.id)
    ElMessage.success(`已克隆为 v${cloned.version} 草稿`)
    await load()
    await openEditor(cloned.id, false)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function formatDateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

onMounted(load)
</script>

<style scoped lang="scss">
.page {
  height: 100%;
  overflow: auto;
  padding: 20px 24px 32px;
  background: var(--pms-bg);
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

.page-sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--pms-muted);
}

.editor {
  padding: 0 4px;
}

.editor-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.editor-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--pms-muted);
}

.readonly-hint {
  color: var(--pms-warning);
}

.name-input {
  width: 320px;
}

.field-table {
  margin-bottom: 14px;
}

.editor-actions {
  display: flex;
  gap: 10px;
  align-items: center;
}
</style>
