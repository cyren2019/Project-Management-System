<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-title">统计看板</div>
        <div class="page-sub">项目状态、近期到期与逾期节点总览</div>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <template v-if="summary">
      <div class="stat-grid">
        <div class="stat-card">
          <div class="stat-label">项目总数</div>
          <div class="stat-value">{{ summary.totalProjects }}</div>
          <div class="stat-foot">不含归档项目</div>
        </div>
        <div class="stat-card accent-blue">
          <div class="stat-label">进行中</div>
          <div class="stat-value">{{ summary.inProgress }}</div>
          <div class="stat-foot">状态为进行中</div>
        </div>
        <div class="stat-card accent-green">
          <div class="stat-label">已完成</div>
          <div class="stat-value">{{ summary.completed }}</div>
          <div class="stat-foot">已标记完成</div>
        </div>
        <div class="stat-card accent-red">
          <div class="stat-label">逾期节点</div>
          <div class="stat-value">{{ summary.overdueMilestones }}</div>
          <div class="stat-foot">待完成且已过期</div>
        </div>
        <div class="stat-card accent-orange">
          <div class="stat-label">未来 7 天到期</div>
          <div class="stat-value">{{ summary.dueIn7Days }}</div>
          <div class="stat-foot">含今天</div>
        </div>
        <div class="stat-card accent-purple">
          <div class="stat-label">未来 30 天到期</div>
          <div class="stat-value">{{ summary.dueIn30Days }}</div>
          <div class="stat-foot">含今天</div>
        </div>
      </div>

      <div class="content-grid">
        <div class="panel">
          <div class="panel-head">
            <span>项目进度</span>
            <span class="panel-hint">按预计结束日期排序</span>
          </div>
          <el-table :data="summary.projectProgress" size="small" @row-click="openProject">
            <el-table-column prop="name" label="项目" min-width="220" show-overflow-tooltip />
            <el-table-column label="状态" width="92">
              <template #default="{ row }">
                <el-tag size="small" :type="statusTag(row.status)">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="进度" width="150">
              <template #default="{ row }">
                <el-progress :percentage="row.progress" :stroke-width="6" />
              </template>
            </el-table-column>
            <el-table-column prop="plannedEndDate" label="预计结束" width="110" />
            <el-table-column prop="ownerName" label="负责人" width="100" />
          </el-table>
        </div>

        <div class="panel">
          <div class="panel-head">
            <span>逾期节点</span>
            <span class="panel-hint">按计划日期排序</span>
          </div>
          <el-table :data="summary.overdueList" size="small" @row-click="openMilestone">
            <el-table-column prop="name" label="节点" min-width="160" show-overflow-tooltip />
            <el-table-column prop="projectName" label="项目" min-width="160" show-overflow-tooltip />
            <el-table-column prop="plannedDate" label="计划日期" width="110" />
            <el-table-column prop="ownerName" label="负责人" width="90" />
          </el-table>
        </div>
      </div>

      <div class="panel status-panel">
        <div class="panel-head"><span>状态分布</span></div>
        <div class="status-row">
          <div v-for="item in statusItems" :key="item.status" class="status-item">
            <el-tag :type="PROJECT_STATUS_TAG[item.status]" effect="light">
              {{ PROJECT_STATUS_LABELS[item.status] }}
            </el-tag>
            <span class="status-count">{{ item.count }}</span>
          </div>
        </div>
      </div>

      <div class="panel activity-panel">
        <div class="panel-head">
          <span>项目日志</span>
          <span class="panel-hint">负责人、权限与转让记录</span>
        </div>
        <ActivityLog :items="activities" show-project empty-text="暂无项目日志" />
      </div>
    </template>

    <el-empty v-else-if="!loading" description="暂无统计数据" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { dashboardApi } from '@/api/dashboard'
import { errorMessage } from '@/api/http'
import ActivityLog from '@/components/common/ActivityLog.vue'
import { PROJECT_STATUS_LABELS, PROJECT_STATUS_TAG, type TagType } from '@/constants'
import type { DashboardActivity, DashboardSummary, ProjectStatus } from '@/types'

const router = useRouter()
const loading = ref(false)
const summary = ref<DashboardSummary | null>(null)
const activities = ref<DashboardActivity[]>([])

const statusItems = computed(() => {
  if (!summary.value) {
    return []
  }
  return (Object.keys(summary.value.statusCounts) as ProjectStatus[])
    .filter((status) => status !== 'ARCHIVED')
    .map((status) => ({ status, count: summary.value?.statusCounts[status] ?? 0 }))
})

async function load() {
  loading.value = true
  try {
    const [summaryResult, activityResult] = await Promise.all([
      dashboardApi.summary(),
      dashboardApi.activities(30).catch(() => [])
    ])
    summary.value = summaryResult
    activities.value = activityResult
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function statusTag(status: string): TagType {
  return PROJECT_STATUS_TAG[status as ProjectStatus] ?? 'info'
}

function statusLabel(status: string) {
  return PROJECT_STATUS_LABELS[status as ProjectStatus] ?? status
}

function openProject(row: { id: number }) {
  void router.push({ path: '/', query: { project: String(row.id) } })
}

function openMilestone(row: { id: number; projectId: number }) {
  void router.push({
    path: '/',
    query: { project: String(row.projectId), milestone: String(row.id) }
  })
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
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 18px;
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.stat-card {
  background: var(--pms-surface);
  border-radius: 10px;
  padding: 16px 18px;
  border-top: 3px solid var(--pms-border);
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.stat-label {
  font-size: 12px;
  color: var(--pms-muted);
}

.stat-value {
  margin-top: 6px;
  font-size: 28px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

.stat-foot {
  margin-top: 4px;
  font-size: 11px;
  color: var(--pms-muted-light);
}

.accent-blue { border-top-color: #3b82f6; }
.accent-green { border-top-color: var(--pms-success); }
.accent-red { border-top-color: var(--pms-danger); }
.accent-orange { border-top-color: var(--pms-warning); }
.accent-purple { border-top-color: var(--pms-primary); }

.content-grid {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.panel {
  background: var(--pms-surface);
  border-radius: 10px;
  padding: 14px 16px 16px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  font-size: 14px;
  font-weight: 600;
  color: var(--pms-text-strong);
  margin-bottom: 10px;
}

.panel-hint {
  font-size: 11px;
  font-weight: 400;
  color: var(--pms-muted-light);
}

.status-panel {
  margin-bottom: 12px;
}

.activity-panel {
  margin-top: 16px;
}

.status-row {
  display: flex;
  gap: 24px;
  flex-wrap: wrap;
}

.status-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-count {
  font-size: 18px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

:deep(.el-table__row) {
  cursor: pointer;
}

@media (max-width: 1200px) {
  .content-grid {
    grid-template-columns: 1fr;
  }
}
</style>
