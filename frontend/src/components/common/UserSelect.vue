<template>
  <el-select
    :model-value="modelValue"
    filterable
    remote
    :remote-method="search"
    :loading="loading"
    :clearable="clearable"
    :disabled="disabled"
    :size="size"
    :placeholder="placeholder"
    style="width: 100%"
    @update:model-value="onChange"
    @visible-change="onVisibleChange"
  >
    <el-option
      v-for="user in visibleOptions"
      :key="user.id"
      :label="user.displayName"
      :value="user.id"
    />
  </el-select>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { userApi } from '@/api/users'
import type { UserLookupItem } from '@/types'

interface UserOption {
  id: number
  displayName: string
}

const props = withDefaults(
  defineProps<{
    modelValue: number | null
    /** 当前已选中的用户。编辑场景下父组件已知姓名时传入，避免下拉框退化成显示 id。 */
    initial?: UserOption | null
    excludeIds?: number[]
    placeholder?: string
    clearable?: boolean
    disabled?: boolean
    size?: 'small' | 'default' | 'large'
  }>(),
  {
    initial: null,
    excludeIds: () => [],
    placeholder: '搜索姓名或账号',
    clearable: false,
    disabled: false,
    size: 'default'
  }
)

const emit = defineEmits<{ (e: 'update:modelValue', value: number | null): void }>()

const fetched = ref<UserLookupItem[]>([])
const selected = ref<UserOption | null>(null)
const loading = ref(false)

const visibleOptions = computed<UserOption[]>(() => {
  const excluded = new Set(props.excludeIds)
  const merged = new Map<number, UserOption>()
  // 已选中的用户必须留在选项里，否则输入框会退化成显示原始 id
  if (selected.value && !excluded.has(selected.value.id)) {
    merged.set(selected.value.id, selected.value)
  }
  for (const item of fetched.value) {
    if (!excluded.has(item.id)) {
      merged.set(item.id, item)
    }
  }
  return [...merged.values()]
})

function syncSelection() {
  if (props.modelValue == null) {
    selected.value = null
    return
  }
  if (props.initial && props.initial.id === props.modelValue) {
    selected.value = { id: props.initial.id, displayName: props.initial.displayName }
    return
  }
  const found = fetched.value.find((user) => user.id === props.modelValue)
  if (found) {
    selected.value = { id: found.id, displayName: found.displayName }
  }
}

async function search(keyword: string) {
  loading.value = true
  try {
    fetched.value = await userApi.lookup(keyword.trim() || undefined)
  } catch {
    // 搜索失败时保留已有选项，不打断填写
  } finally {
    loading.value = false
    syncSelection()
  }
}

function onVisibleChange(visible: boolean) {
  if (visible && fetched.value.length === 0) {
    void search('')
  }
}

function onChange(value: number | null | undefined) {
  const next = typeof value === 'number' ? value : null
  const found = visibleOptions.value.find((user) => user.id === next)
  selected.value = found ? { id: found.id, displayName: found.displayName } : null
  emit('update:modelValue', next)
}

watch(() => props.modelValue, syncSelection, { immediate: true })
watch(() => props.initial, syncSelection, { immediate: true })

onMounted(() => {
  void search('')
})
</script>
