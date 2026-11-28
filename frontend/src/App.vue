<template>
  <el-config-provider :locale="elementLocale">
    <router-view />
  </el-config-provider>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import enUs from 'element-plus/es/locale/lang/en'
import { currentLocale } from '@/i18n'

const elementLocale = computed(() => (currentLocale() === 'en-US' ? enUs : zhCn))
</script>
