<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="page-title">字典管理</div>
        <div class="page-sub">项目类型与节点类型的名称、颜色与启用状态</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增字典项</el-button>
    </div>

    <el-tabs v-model="activeCategory">
      <el-tab-pane label="项目类型" name="PROJECT_TYPE" />
      <el-tab-pane label="节点类型" name="MILESTONE_TYPE" />
    </el-tabs>

    <el-table :data="filteredItems" v-loading="loading" size="small" border>
      <el-table-column prop="code" label="编码" width="140" />
      <el-table-column prop="label" label="名称" min-width="180" />
      <el-table-column label="颜色" width="130">
        <template #default="{ row }">
          <span class="color-cell">
            <span class="color-dot" :style="{ background: row.color || 'var(--pms-muted)' }" />
            {{ row.color || '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.enabled ? 'success' : 'info'">
            {{ row.enabled ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button text size="small" @click="openEdit(row)">编辑</el-button>
          <el-button text size="small" type="danger" @click="removeItem(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogOpen" :title="editing ? '编辑字典项' : '新增字典项'" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="分类">
          <el-select v-model="form.category" :disabled="!!editing" style="width: 100%">
            <el-option label="项目类型" value="PROJECT_TYPE" />
            <el-option label="节点类型" value="MILESTONE_TYPE" />
          </el-select>
        </el-form-item>
        <el-form-item label="编码">
          <el-input
            v-model="form.code"
            :disabled="!!editing"
            placeholder="大写字母、数字、下划线，如 AI"
          />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="form.label" maxlength="100" />
        </el-form-item>
        <el-form-item label="颜色">
          <el-color-picker v-model="form.color" :predefine="predefinedColors" />
          <span class="color-preview" :style="{ background: form.color || 'var(--pms-muted)' }" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { dictionaryApi } from '@/api/dictionaries'
import { errorMessage } from '@/api/http'
import { useDictionaryStore } from '@/stores/dictionaries'
import type { DictCategory, DictItem } from '@/types'

const dictionaryStore = useDictionaryStore()

const items = ref<DictItem[]>([])
const loading = ref(false)
const activeCategory = ref<DictCategory>('PROJECT_TYPE')
const dialogOpen = ref(false)
const editing = ref<DictItem | null>(null)
const saving = ref(false)

const predefinedColors = ['#d946ef', 'var(--pms-primary)', '#3b82f6', 'var(--pms-success)', 'var(--pms-warning)', 'var(--pms-danger)', 'var(--pms-muted)']

const form = reactive({
  category: 'PROJECT_TYPE' as DictCategory,
  code: '',
  label: '',
  color: 'var(--pms-primary)',
  sortOrder: 0,
  enabled: true
})

const filteredItems = computed(() =>
  items.value.filter((item) => item.category === activeCategory.value))

async function load() {
  loading.value = true
  try {
    items.value = await dictionaryApi.adminList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, {
    category: activeCategory.value,
    code: '',
    label: '',
    color: 'var(--pms-primary)',
    sortOrder: items.value.filter((i) => i.category === activeCategory.value).length * 10,
    enabled: true
  })
  dialogOpen.value = true
}

function openEdit(item: DictItem) {
  editing.value = item
  Object.assign(form, {
    category: item.category,
    code: item.code,
    label: item.label,
    color: item.color ?? 'var(--pms-primary)',
    sortOrder: item.sortOrder ?? 0,
    enabled: item.enabled ?? true
  })
  dialogOpen.value = true
}

async function submit() {
  if (!form.code.trim() || !form.label.trim()) {
    ElMessage.warning('编码与名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload: DictItem = {
      category: form.category,
      code: form.code.trim().toUpperCase(),
      label: form.label.trim(),
      color: form.color,
      sortOrder: form.sortOrder,
      enabled: form.enabled
    }
    if (editing.value?.id) {
      await dictionaryApi.update(editing.value.id, payload)
      ElMessage.success('字典项已更新')
    } else {
      await dictionaryApi.create(payload)
      ElMessage.success('字典项已创建')
    }
    dialogOpen.value = false
    await load()
    await dictionaryStore.load(true)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function removeItem(item: DictItem) {
  if (!item.id) {
    return
  }
  const usedBy = item.category === 'PROJECT_TYPE' ? '项目' : '节点'
  try {
    await ElMessageBox.confirm(
      `删除后不可恢复；已被${usedBy}使用的类型无法删除。确认删除「${item.label}」？`,
      '删除字典项',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await dictionaryApi.remove(item.id)
    ElMessage.success('字典项已删除')
    await load()
    await dictionaryStore.load(true)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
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
  margin-bottom: 8px;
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

.color-cell {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--pms-muted);
}

.color-dot,
.color-preview {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  display: inline-block;
}

.color-preview {
  margin-left: 10px;
}
</style>
