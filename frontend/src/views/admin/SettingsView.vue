<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="page-title">系统参数</div>
        <div class="page-sub">部分参数即时生效，上传大小由部署环境变量控制</div>
      </div>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </div>

    <div class="panel" v-loading="loading">
      <el-form label-width="200px">
        <el-form-item label="允许普通用户创建项目">
          <el-switch v-model="form.allowUserCreateProject" />
          <div class="help">
            关闭后仅系统管理员与项目管理员可创建项目。
          </div>
        </el-form-item>

        <el-form-item label="节点到期提醒天数">
          <el-input-number v-model="form.reminderDays" :min="0" :max="30" :step="1" />
          <span class="unit">天</span>
          <div class="help">
            每日 08:00 扫描「今天 + N 天」到期的节点并发送站内通知；逾期节点只提醒一次。
          </div>
        </el-form-item>

        <el-form-item label="单附件大小上限">
          <el-tag type="info">50 MB</el-tag>
          <div class="help">
            由后端环境变量 UPLOAD_MAX_MB 控制，修改后需重启后端服务；页面仅展示当前约定值。
          </div>
        </el-form-item>

        <el-form-item label="支持的文件类型">
          <div class="file-types">
            pdf、doc、docx、xls、xlsx、ppt、pptx、png、jpg、jpeg、txt、md、zip
          </div>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { settingApi } from '@/api/settings'
import { errorMessage } from '@/api/http'

const loading = ref(false)
const saving = ref(false)
const form = reactive({
  allowUserCreateProject: true,
  reminderDays: 3
})

async function load() {
  loading.value = true
  try {
    const settings = await settingApi.adminGet()
    form.allowUserCreateProject = Boolean(settings.allow_user_create_project ?? true)
    form.reminderDays = Number(settings.reminder_days ?? 3)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await settingApi.adminUpdate({
      allow_user_create_project: form.allowUserCreateProject,
      reminder_days: form.reminderDays
    })
    ElMessage.success('系统参数已保存')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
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
  max-width: 780px;
  background: var(--pms-surface);
  border-radius: 10px;
  padding: 24px 24px 8px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.help {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  color: var(--pms-muted-light);
  line-height: 1.5;
}

.unit {
  margin-left: 8px;
  font-size: 13px;
  color: var(--pms-muted);
}

.file-types {
  font-size: 13px;
  color: var(--pms-text-secondary);
}
</style>
