<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="page-title">用户管理</div>
        <div class="page-sub">账号创建、角色调整、禁用与密码重置</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建用户</el-button>
    </div>

    <div class="toolbar">
      <el-input
        v-model="keyword"
        class="search"
        placeholder="搜索用户名 / 姓名 / 邮箱"
        clearable
        :prefix-icon="Search"
        @keyup.enter="reload"
        @clear="reload"
      />
      <el-button @click="reload">搜索</el-button>
    </div>

    <el-table :data="users" v-loading="loading" size="small" border>
      <el-table-column prop="username" label="用户名" width="150" />
      <el-table-column prop="displayName" label="姓名" width="130" />
      <el-table-column label="全局角色" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="row.globalRole === 'SYS_ADMIN' ? 'danger' : 'info'">
            {{ roleLabel(row.globalRole) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
            {{ row.status === 'ACTIVE' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="email" label="邮箱" min-width="170" show-overflow-tooltip />
      <el-table-column prop="phone" label="电话" width="130" />
      <el-table-column label="最后登录" width="150">
        <template #default="{ row }">{{ formatDateTime(row.lastLoginAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button text size="small" @click="openEdit(row)">编辑</el-button>
          <el-button text size="small" @click="openReset(row)">重置密码</el-button>
        </template>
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

    <el-dialog v-model="dialogOpen" :title="editing ? '编辑用户' : '新建用户'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!editing" placeholder="3-50 位字母数字" />
        </el-form-item>
        <el-form-item v-if="!editing" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="姓名" prop="displayName">
          <el-input v-model="form.displayName" maxlength="100" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="电话">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="全局角色">
          <el-select v-model="form.globalRole" style="width: 100%">
            <el-option
              v-for="item in GLOBAL_ROLE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="editing" label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetOpen" title="重置密码" width="420px">
      <p class="reset-hint">
        为用户「{{ resetTarget?.displayName }}」设置临时密码，用户下次登录后必须修改。
      </p>
      <el-input v-model="newPassword" type="password" show-password placeholder="至少 8 位" />
      <template #footer>
        <el-button @click="resetOpen = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { userApi, type UserCreatePayload, type UserUpdatePayload } from '@/api/users'
import { ApiError, errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { GLOBAL_ROLE_LABELS, GLOBAL_ROLE_OPTIONS } from '@/constants'
import type { GlobalRole, User, UserStatus } from '@/types'

const auth = useAuthStore()

const users = ref<User[]>([])
const total = ref(0)
const page = ref(1)
const size = 20
const keyword = ref('')
const loading = ref(false)

const dialogOpen = ref(false)
const editing = ref<User | null>(null)
const formRef = ref<FormInstance>()
const saving = ref(false)
const form = reactive({
  username: '',
  password: '',
  displayName: '',
  email: '',
  phone: '',
  globalRole: 'USER' as GlobalRole,
  status: 'ACTIVE' as UserStatus
})

const resetOpen = ref(false)
const resetTarget = ref<User | null>(null)
const newPassword = ref('')
const resetting = ref(false)

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9._-]{3,50}$/, message: '3-50 位字母、数字、点、下划线或短横线', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 8, max: 72, message: '密码长度需为 8-72 位', trigger: 'blur' }
  ],
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const result = await userApi.list({ keyword: keyword.value || undefined, page: page.value, size })
    users.value = result.items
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

function openCreate() {
  editing.value = null
  Object.assign(form, {
    username: '',
    password: '',
    displayName: '',
    email: '',
    phone: '',
    globalRole: 'USER' as GlobalRole,
    status: 'ACTIVE' as UserStatus
  })
  dialogOpen.value = true
}

function openEdit(user: User) {
  editing.value = user
  Object.assign(form, {
    username: user.username,
    password: '',
    displayName: user.displayName,
    email: user.email ?? '',
    phone: user.phone ?? '',
    globalRole: user.globalRole,
    status: user.status
  })
  dialogOpen.value = true
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      let currentPassword: string | undefined
      const self = auth.user?.id === editing.value.id
      const permissionChanged = editing.value.globalRole !== form.globalRole
        || editing.value.status !== form.status
      if (self && permissionChanged) {
        const confirmed = await ElMessageBox.prompt(
          '修改自己的全局角色或状态需要验证当前账号密码。',
          '密码确认',
          {
            inputType: 'password',
            inputPlaceholder: '当前账号密码',
            inputValidator: (value: string) => (value ? true : '请输入密码')
          }
        ).catch(() => null)
        if (!confirmed) {
          return
        }
        currentPassword = confirmed.value
      }
      const payload: UserUpdatePayload = {
        displayName: form.displayName.trim(),
        email: form.email || null,
        phone: form.phone || null,
        globalRole: form.globalRole,
        status: form.status,
        currentPassword
      }
      const updated = await userApi.update(editing.value.id, payload)
      if (auth.user?.id === updated.id) {
        auth.setUser(updated)
      }
      ElMessage.success('用户已更新')
    } else {
      const payload: UserCreatePayload = {
        username: form.username.trim(),
        password: form.password,
        displayName: form.displayName.trim(),
        email: form.email || null,
        phone: form.phone || null,
        globalRole: form.globalRole
      }
      await userApi.create(payload)
      ElMessage.success('用户已创建')
    }
    dialogOpen.value = false
    await load()
  } catch (error) {
    if (error instanceof ApiError && error.code === 'PASSWORD_MISMATCH') {
      ElMessage.error('密码错误，请重试')
    } else if (error instanceof ApiError && error.code === 'PASSWORD_CONFIRM_LOCKED') {
      ElMessage.error(error.message)
    } else {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    saving.value = false
  }
}

function openReset(user: User) {
  resetTarget.value = user
  newPassword.value = ''
  resetOpen.value = true
}

async function submitReset() {
  if (!resetTarget.value) {
    return
  }
  if (newPassword.value.length < 8) {
    ElMessage.warning('密码至少 8 位')
    return
  }
  resetting.value = true
  try {
    await userApi.resetPassword(resetTarget.value.id, newPassword.value)
    ElMessage.success('密码已重置')
    resetOpen.value = false
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    resetting.value = false
  }
}

function roleLabel(role: string) {
  return GLOBAL_ROLE_LABELS[role as GlobalRole] ?? role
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

.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}

.search {
  width: 300px;
}

.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}

.reset-hint {
  font-size: 13px;
  color: var(--pms-muted);
  margin-top: 0;
}
</style>
