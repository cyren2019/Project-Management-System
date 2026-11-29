<template>
  <el-dialog
    v-model="visible"
    :title="isEdit ? '编辑子项目' : '新建子项目'"
    width="480px"
    append-to-body
    destroy-on-close
    :close-on-click-modal="false"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-form-item label="子项目名称" prop="name">
        <el-input
          v-model="form.name"
          maxlength="100"
          show-word-limit
          placeholder="例如：一期上线"
        />
      </el-form-item>
      <el-form-item label="时间范围" prop="range">
        <el-date-picker
          v-model="form.range"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 100%"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <div class="dialog-footer">
        <el-button
          v-if="isEdit"
          type="danger"
          plain
          :loading="deleting"
          @click="remove"
        >
          删除
        </el-button>
        <el-button @click="close">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { subProjectApi } from '@/api/subprojects'
import { ApiError, errorMessage } from '@/api/http'
import { useWorkspaceStore } from '@/stores/workspace'

const workspace = useWorkspaceStore()

const formRef = ref<FormInstance>()
const saving = ref(false)
const deleting = ref(false)

const form = reactive<{ name: string; range: string[] | null }>({
  name: '',
  range: null
})

const isEdit = computed(() => workspace.editingSubProject != null)

const visible = computed({
  get: () => workspace.subProjectDialogOpen,
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入子项目名称', trigger: 'blur' }],
  range: [{
    validator: (_rule, value: string[] | null, callback) => {
      if (!value || value.length !== 2 || !value[0] || !value[1]) {
        callback(new Error('请选择时间范围'))
        return
      }
      callback()
    },
    trigger: 'change'
  }]
}

watch(() => workspace.subProjectDialogOpen, (open) => {
  if (!open) {
    return
  }
  const editing = workspace.editingSubProject
  form.name = editing?.name ?? ''
  form.range = editing ? [editing.startDate, editing.endDate] : null
  void nextTick(() => formRef.value?.clearValidate())
}, { immediate: true })

function payload() {
  const range = form.range ?? []
  return {
    name: form.name.trim(),
    startDate: range[0] ?? '',
    endDate: range[1] ?? ''
  }
}

async function submit() {
  const projectId = workspace.subProjectProjectId
  if (!formRef.value || projectId == null) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  const editing = workspace.editingSubProject
  saving.value = true
  try {
    if (editing) {
      await subProjectApi.update(editing.id, { ...payload(), version: editing.version })
      ElMessage.success('子项目已更新')
    } else {
      await subProjectApi.create(projectId, payload())
      ElMessage.success('子项目已创建')
    }
    close()
    await workspace.refreshAfterSubProjectChange(projectId, !editing)
  } catch (error) {
    if (error instanceof ApiError && error.code === 'VERSION_CONFLICT') {
      ElMessage.error('子项目已被他人修改，请刷新后重试')
    } else {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    saving.value = false
  }
}

async function remove() {
  const editing = workspace.editingSubProject
  if (!editing) {
    return
  }
  const confirmed = await ElMessageBox.confirm(
    '删除后不可恢复，确定删除该子项目？',
    '删除子项目',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  ).then(() => true).catch(() => false)
  if (!confirmed) {
    return
  }
  deleting.value = true
  try {
    await subProjectApi.remove(editing.id)
    ElMessage.success('子项目已删除')
    close()
    await workspace.refreshAfterSubProjectChange(editing.projectId)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    deleting.value = false
  }
}

function close() {
  workspace.closeSubProjectDialog()
}
</script>

<style scoped lang="scss">
.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.dialog-footer :deep(.el-button:first-child) {
  margin-right: auto;
  margin-left: 0;
}
</style>
