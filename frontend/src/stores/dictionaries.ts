import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { dictionaryApi } from '@/api/dictionaries'
import type { DictCategory, DictItem, DictionaryMap } from '@/types'

export const useDictionaryStore = defineStore('dictionaries', () => {
  const data = ref<DictionaryMap>({ PROJECT_TYPE: [], MILESTONE_TYPE: [] })
  const loaded = ref(false)
  const loading = ref(false)

  const projectTypes = computed(() => data.value.PROJECT_TYPE)
  const milestoneTypes = computed(() => data.value.MILESTONE_TYPE)

  async function load(force = false) {
    if (loaded.value && !force) {
      return data.value
    }
    loading.value = true
    try {
      data.value = await dictionaryApi.list()
      loaded.value = true
      return data.value
    } finally {
      loading.value = false
    }
  }

  function findByCode(category: DictCategory, code?: string | null): DictItem | undefined {
    if (!code) {
      return undefined
    }
    return data.value[category].find((item) => item.code === code)
  }

  function labelOf(category: DictCategory, code?: string | null): string {
    return findByCode(category, code)?.label ?? code ?? ''
  }

  function colorOf(category: DictCategory, code?: string | null): string {
    return findByCode(category, code)?.color ?? '#6b7280'
  }

  return {
    data,
    loaded,
    loading,
    projectTypes,
    milestoneTypes,
    load,
    findByCode,
    labelOf,
    colorOf
  }
})
