import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { authApi } from '@/api/auth'
import type { User } from '@/types'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<User | null>(null)
  const initialized = ref(false)
  const loading = ref(false)

  const isAuthenticated = computed(() => user.value !== null)
  const isSysAdmin = computed(() => user.value?.globalRole === 'SYS_ADMIN')
  const isGlobalAdmin = computed(() =>
    user.value?.globalRole === 'SYS_ADMIN' || user.value?.globalRole === 'PROJECT_ADMIN')

  async function initialize() {
    if (initialized.value) {
      return
    }
    loading.value = true
    try {
      user.value = await authApi.me()
    } catch {
      user.value = null
    } finally {
      initialized.value = true
      loading.value = false
    }
  }

  async function login(username: string, password: string) {
    user.value = await authApi.login(username, password)
    initialized.value = true
    return user.value
  }

  async function logout() {
    try {
      await authApi.logout()
    } finally {
      user.value = null
    }
  }

  function setUser(next: User) {
    user.value = next
  }

  return {
    user,
    initialized,
    loading,
    isAuthenticated,
    isSysAdmin,
    isGlobalAdmin,
    initialize,
    login,
    logout,
    setUser
  }
})
