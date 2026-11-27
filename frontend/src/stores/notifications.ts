import { ref } from 'vue'
import { defineStore } from 'pinia'
import { notificationApi } from '@/api/notifications'
import type { NotificationItem } from '@/types'

export const useNotificationStore = defineStore('notifications', () => {
  const unreadCount = ref(0)
  const items = ref<NotificationItem[]>([])
  const total = ref(0)
  const loading = ref(false)
  const unreadOnly = ref(false)
  let timer: number | undefined

  async function refreshUnread() {
    try {
      unreadCount.value = await notificationApi.unreadCount()
    } catch {
      // keep previous value; polling should stay silent
    }
  }

  async function load(page = 1, size = 20) {
    loading.value = true
    try {
      const result = await notificationApi.list({ unreadOnly: unreadOnly.value, page, size })
      items.value = result.items
      total.value = result.total
      await refreshUnread()
    } finally {
      loading.value = false
    }
  }

  async function markRead(id: number) {
    await notificationApi.markRead(id)
    const item = items.value.find((n) => n.id === id)
    if (item) {
      item.readAt = new Date().toISOString()
    }
    await refreshUnread()
  }

  async function markAllRead() {
    await notificationApi.markAllRead()
    items.value.forEach((item) => {
      if (!item.readAt) {
        item.readAt = new Date().toISOString()
      }
    })
    unreadCount.value = 0
  }

  function startPolling() {
    stopPolling()
    timer = window.setInterval(refreshUnread, 60000)
    window.addEventListener('focus', refreshUnread)
  }

  function stopPolling() {
    if (timer !== undefined) {
      window.clearInterval(timer)
      timer = undefined
    }
    window.removeEventListener('focus', refreshUnread)
  }

  return {
    unreadCount,
    items,
    total,
    loading,
    unreadOnly,
    refreshUnread,
    load,
    markRead,
    markAllRead,
    startPolling,
    stopPolling
  }
})
