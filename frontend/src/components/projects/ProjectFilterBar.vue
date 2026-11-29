<template>
  <div class="filter-bar">
    <el-input
      v-model="workspace.filters.keyword"
      class="filter-search"
      :placeholder="t('workspace.searchPlaceholder')"
      clearable
      :prefix-icon="Search"
    />
    <el-select
      v-model="workspace.filters.typeCode"
      class="filter-select"
      :placeholder="t('workspace.filterType')"
      clearable
    >
      <el-option
        v-for="item in dictionaries.projectTypes"
        :key="item.code"
        :label="item.label"
        :value="item.code"
      />
    </el-select>
    <el-select
      v-model="workspace.filters.status"
      class="filter-select"
      :placeholder="t('workspace.filterStatus')"
      clearable
    >
      <el-option
        v-for="item in PROJECT_STATUS_OPTIONS"
        :key="item.value"
        :label="item.label"
        :value="item.value"
      />
    </el-select>
    <span v-if="workspace.filters.status === 'ARCHIVED'" class="filter-label">
      已归档项目仅在列表中显示
    </span>
    <span class="filter-label">{{ t('workspace.filterPeriod') }}</span>
    <el-date-picker
      v-model="dateRange"
      class="filter-dates"
      type="daterange"
      value-format="YYYY-MM-DD"
      range-separator="~"
      :start-placeholder="t('workspace.filterStart')"
      :end-placeholder="t('workspace.filterEnd')"
      :clearable="true"
    />
    <el-button
      text
      class="filter-clear"
      :disabled="!hasFilters"
      @click="workspace.resetFilters()"
    >
      {{ t('workspace.clearFilters') }}
    </el-button>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Search } from '@element-plus/icons-vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { useDictionaryStore } from '@/stores/dictionaries'
import { PROJECT_STATUS_OPTIONS } from '@/constants'

const { t } = useI18n()
const workspace = useWorkspaceStore()
const dictionaries = useDictionaryStore()

const hasFilters = computed(() =>
  !!(workspace.filters.keyword || workspace.filters.typeCode || workspace.filters.status
    || workspace.filters.filterFrom || workspace.filters.filterTo))

const dateRange = computed<string[] | null>({
  get: () => (workspace.filters.filterFrom && workspace.filters.filterTo
    ? [workspace.filters.filterFrom, workspace.filters.filterTo]
    : null),
  set: (value: string[] | null) => {
    workspace.filters.filterFrom = value?.[0] ?? ''
    workspace.filters.filterTo = value?.[1] ?? ''
  }
})
</script>

<style scoped lang="scss">
.filter-bar {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  background: var(--pms-surface);
  border-bottom: 1px solid var(--pms-border);
  flex-wrap: wrap;
}

.filter-search {
  width: 280px;
  flex: 0 0 280px;
}

.filter-select {
  width: 132px;
  flex: 0 0 132px;
}

.filter-label {
  margin-left: 8px;
  font-size: 12px;
  color: var(--pms-muted);
  white-space: nowrap;
}

/* 日期选择器根节点拿不到 scoped 属性，且自带 el-input__wrapper 的 flex-grow。 */
.filter-bar :deep(.filter-dates) {
  width: 240px;
  flex: 0 0 240px;
}

.filter-clear {
  margin-left: 4px;
}

@media (max-width: 1100px) {
  .filter-search {
    width: 220px;
    flex: 0 0 220px;
  }

  .filter-bar :deep(.filter-dates) {
    width: 220px;
    flex: 0 0 220px;
  }
}
</style>
