<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="page-title">日志中心</div>
        <div class="page-sub">按当前账号权限展示系统、故障、告警、通知、项目与权限日志</div>
      </div>
      <el-button :icon="Refresh" @click="reload">刷新</el-button>
    </div>

    <div class="panel" v-loading="loading">
      <div class="category-bar">
        <el-radio-group v-model="activeCategory" @change="reload">
          <el-radio-button value="ALL">全部</el-radio-button>
          <el-radio-button
            v-for="item in categories"
            :key="item"
            :value="item"
          >
            {{ LOG_CATEGORY_LABELS[item] || item }}
          </el-radio-button>
        </el-radio-group>
      </div>

      <div class="filters">
        <el-select
          v-model="projectId"
          clearable
          filterable
          placeholder="全部项目"
          class="filter-project"
        >
          <el-option
            v-for="project in projects"
            :key="project.id"
            :label="project.name"
            :value="project.id"
          />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          class="filter-dates"
        />
        <el-input
          v-model="keyword"
          clearable
          placeholder="搜索动作或内容"
          class="filter-keyword"
          @keyup.enter="reload"
        />
        <el-button type="primary" @click="reload">查询</el-button>
        <el-button text @click="resetFilters">重置</el-button>
      </div>

      <el-table
        :data="items"
        size="small"
        class="log-table"
        empty-text="当前筛选条件下没有日志"
      >
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="分类" width="96">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="LOG_CATEGORY_TAG[row.category] || 'info'">
              {{ LOG_CATEGORY_LABELS[row.category] || row.category }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="级别" width="76">
          <template #default="{ row }">
            <el-tag size="small" effect="light" :type="LOG_LEVEL_TAG[row.level] || 'info'">
              {{ row.level }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="内容" min-width="320" show-overflow-tooltip />
        <el-table-column label="项目" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.projectName || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作者" width="110">
          <template #default="{ row }">{{ row.actor?.displayName || '系统' }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { logApi } from '@/api/logs'
import { projectApi } from '@/api/projects'
import { errorMessage } from '@/api/http'
import { LOG_CATEGORY_LABELS, LOG_CATEGORY_TAG, LOG_LEVEL_TAG } from '@/constants'
import type { LogCategory, LogItem, ProjectListItem } from '@/types'

const categories = ref<LogCategory[]>([])
const activeCategory = ref<'ALL' | LogCategory>('ALL')
const projects = ref<ProjectListItem[]>([])
const projectId = ref<number | null>(null)
const dateRange = ref<string[] | null>(null)
const keyword = ref('')
const items = ref<LogItem[]>([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)

const categoryParam = computed(() =>
  activeCategory.value === 'ALL' ? undefined : activeCategory.value)

async function load() {
  loading.value = true
  try {
    const result = await logApi.list({
      categories: categoryParam.value,
      projectId: projectId.value ?? undefined,
      from: dateRange.value?.[0] ?? undefined,
      to: dateRange.value?.[1] ?? undefined,
      keyword: keyword.value.trim() || undefined,
      page: page.value,
      size
    })
    items.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  void load()
}

function resetFilters() {
  activeCategory.value = 'ALL'
  projectId.value = null
  dateRange.value = null
  keyword.value = ''
  reload()
}

async function loadOptions() {
  try {
    const [allowed, projectResult] = await Promise.all([
      logApi.categories(),
      projectApi.list({ page: 1, size: 200 }).catch(() => null)
    ])
    categories.value = allowed
    projects.value = projectResult?.items ?? []
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function formatTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

onMounted(() => {
  void loadOptions()
  void load()
})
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
  align-items: flex-start;
  justify-content: space-between;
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

.panel {
  padding: 16px 18px;
  background: var(--pms-surface);
  border-radius: 10px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.category-bar {
  margin-bottom: 12px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.filter-project {
  width: 180px;
}

.filter-keyword {
  width: 220px;
}

.filters :deep(.filter-dates) {
  width: 240px;
  flex: 0 0 240px;
}

.log-table {
  width: 100%;
}

.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
</style>
