<template>
  <div>
    <div class="page-toolbar">
      <h3>{{ title }}</h3>
    </div>
    <el-empty :description="`${title} · 功能建设中`" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => (route.meta.title as string) || '模块')
</script>
