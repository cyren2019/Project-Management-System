import { defineStore } from 'pinia'
import { ref, watch } from 'vue'

export type ThemeName = 'indigo' | 'pine' | 'clay'
export type ThemeMode = 'light' | 'dark'

export const THEME_OPTIONS: { value: ThemeName; label: string; swatch: string }[] = [
  { value: 'indigo', label: '靛青', swatch: '#6366f1' },
  { value: 'pine', label: '松绿', swatch: '#0d9488' },
  { value: 'clay', label: '赭石', swatch: '#b45309' }
]

const STORAGE_KEY = 'pms.ui.theme'

interface Persisted {
  theme: ThemeName
  mode: ThemeMode
}

function readPersisted(): Persisted {
  const fallback: Persisted = {
    theme: 'indigo',
    mode: window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
  }
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return fallback
    }
    const parsed = JSON.parse(raw) as Partial<Persisted>
    const theme = THEME_OPTIONS.some((item) => item.value === parsed.theme)
      ? (parsed.theme as ThemeName)
      : fallback.theme
    const mode = parsed.mode === 'dark' || parsed.mode === 'light' ? parsed.mode : fallback.mode
    return { theme, mode }
  } catch {
    return fallback
  }
}

export const useThemeStore = defineStore('theme', () => {
  const stored = readPersisted()
  const theme = ref<ThemeName>(stored.theme)
  const mode = ref<ThemeMode>(stored.mode)

  function apply() {
    const root = document.documentElement
    root.dataset.theme = theme.value
    root.dataset.mode = mode.value
    // Element Plus 的暗色变量挂在 html.dark 上
    root.classList.toggle('dark', mode.value === 'dark')
  }

  function persist() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ theme: theme.value, mode: mode.value }))
    } catch {
      // 隐私模式下写入会失败，忽略即可
    }
  }

  function setTheme(next: ThemeName) {
    theme.value = next
  }

  function setMode(next: ThemeMode) {
    mode.value = next
  }

  function toggleMode() {
    mode.value = mode.value === 'dark' ? 'light' : 'dark'
  }

  watch([theme, mode], () => {
    apply()
    persist()
  }, { immediate: true })

  return { theme, mode, setTheme, setMode, toggleMode }
})
