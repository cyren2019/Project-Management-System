<template>
  <el-drawer v-model="visible" size="520px" :with-header="false" append-to-body>
    <div class="drawer-head">
      <span class="drawer-label">项目属性</span>
      <el-button text circle aria-label="关闭" title="关闭" @click="close">
        <el-icon><Close /></el-icon>
      </el-button>
    </div>
    <ProjectDetailPanel />
  </el-drawer>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { Close } from '@element-plus/icons-vue'
import { useWorkspaceStore } from '@/stores/workspace'
import ProjectDetailPanel from './ProjectDetailPanel.vue'

const workspace = useWorkspaceStore()

const visible = computed({
  get: () => workspace.drawer === 'project',
  set: (value: boolean) => {
    if (!value) {
      close()
    }
  }
})

function close() {
  workspace.closeDrawer()
}
</script>

<style scoped lang="scss">
.drawer-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 4px;
}

.drawer-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-muted);
}
</style>
