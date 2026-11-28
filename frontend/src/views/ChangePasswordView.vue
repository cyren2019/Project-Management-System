<template>
  <div class="password-page">
    <div class="password-card">
      <div class="card-head">
        <div class="title">{{ t('auth.changePassword') }}</div>
        <div class="sub">
          {{ mustChange ? t('auth.changePasswordHintMust') : t('auth.changePasswordHint') }}
        </div>
      </div>

      <el-alert
        v-if="mustChange"
        type="warning"
        :closable="false"
        show-icon
        :title="t('auth.tempPasswordNotice')"
        class="notice"
      />

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item :label="t('auth.oldPassword')" prop="oldPassword">
          <el-input v-model="form.oldPassword" type="password" show-password size="large" />
        </el-form-item>
        <el-form-item :label="t('auth.newPassword')" prop="newPassword">
          <el-input v-model="form.newPassword" type="password" show-password size="large" />
        </el-form-item>
        <el-form-item :label="t('auth.confirmPassword')" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            size="large"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          {{ t('auth.saveNewPassword') }}
        </el-button>
      </el-form>

      <div v-if="!mustChange" class="foot">
        <el-button text @click="router.push('/')">{{ t('auth.backToWorkspace') }}</el-button>
      </div>
      <div v-else class="foot">
        <el-button text @click="logout">{{ t('auth.logout') }}</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { authApi } from '@/api/auth'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const { t } = useI18n()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const mustChange = computed(() => !!auth.user?.mustChangePassword)

const rules: FormRules = {
  oldPassword: [{ required: true, message: () => t('auth.oldPasswordRequired'), trigger: 'blur' }],
  newPassword: [
    { required: true, message: () => t('auth.newPasswordRequired'), trigger: 'blur' },
    { min: 8, max: 72, message: () => t('auth.passwordRule'), trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: () => t('auth.confirmRequired'), trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (value !== form.newPassword) {
          callback(new Error(t('auth.passwordMismatch')))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    const user = await authApi.changePassword(form.oldPassword, form.newPassword)
    auth.setUser(user)
    ElMessage.success(t('auth.passwordUpdated'))
    await router.replace('/')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function logout() {
  try {
    await auth.logout()
  } finally {
    await router.replace('/login')
  }
}
</script>

<style scoped lang="scss">
.password-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--pms-bg);
}

.password-card {
  width: 420px;
  background: var(--pms-surface);
  border-radius: 14px;
  padding: 30px 32px 22px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.1);
}

.card-head {
  margin-bottom: 16px;
}

.title {
  font-size: 20px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

.sub {
  margin-top: 6px;
  font-size: 13px;
  color: var(--pms-muted);
  line-height: 1.6;
}

.notice {
  margin-bottom: 16px;
}

.submit {
  width: 100%;
  margin-top: 6px;
}

.foot {
  margin-top: 12px;
  text-align: center;
}
</style>
