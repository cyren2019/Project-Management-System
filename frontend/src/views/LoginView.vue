<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-block">
        <div class="logo">PMS</div>
        <div>
          <div class="brand-title">{{ t('app.fullName') }}</div>
          <div class="brand-sub">{{ t('app.tagline') }}</div>
        </div>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item :label="t('auth.username')" prop="username">
          <el-input
            v-model="form.username"
            size="large"
            :placeholder="t('auth.usernamePlaceholder')"
            autocomplete="username"
            :prefix-icon="User"
          />
        </el-form-item>
        <el-form-item :label="t('auth.password')" prop="password">
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            show-password
            :placeholder="t('auth.passwordPlaceholder')"
            autocomplete="current-password"
            :prefix-icon="Lock"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button
          type="primary"
          size="large"
          class="login-button"
          :loading="loading"
          @click="submit"
        >
          {{ t('auth.login') }}
        </el-button>
      </el-form>

      <div class="login-foot">{{ t('auth.footNote') }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { ensureCsrf } from '@/api/http'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const { t } = useI18n()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const rules: FormRules = {
  username: [{ required: true, message: () => t('auth.usernameRequired'), trigger: 'blur' }],
  password: [{ required: true, message: () => t('auth.passwordRequired'), trigger: 'blur' }]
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
    await ensureCsrf()
    const user = await auth.login(form.username.trim(), form.password)
    if (user.mustChangePassword) {
      ElMessage.warning(t('auth.firstLoginChangePassword'))
      await router.replace('/change-password')
      return
    }
    const requested = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const redirect = requested.startsWith('/') && !requested.startsWith('//') ? requested : '/'
    await router.replace(redirect)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background:
    radial-gradient(circle at 15% 20%, rgba(99, 102, 241, 0.18), transparent 42%),
    radial-gradient(circle at 85% 80%, rgba(217, 70, 239, 0.14), transparent 45%),
    var(--pms-bg);
}

.login-card {
  width: 380px;
  padding: 32px 32px 24px;
  background: var(--pms-surface);
  border-radius: 14px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.12);
}

.brand-block {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 28px;
}

.logo {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: linear-gradient(135deg, var(--pms-primary), #a855f7);
  color: var(--pms-on-primary);
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  letter-spacing: 1px;
}

.brand-title {
  font-size: 18px;
  font-weight: 700;
  color: var(--pms-text-strong);
}

.brand-sub {
  font-size: 12px;
  color: var(--pms-muted-light);
  margin-top: 2px;
}

.login-button {
  width: 100%;
  margin-top: 6px;
}

.login-foot {
  margin-top: 20px;
  text-align: center;
  font-size: 12px;
  color: var(--pms-muted-light);
}
</style>
