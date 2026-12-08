<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="logo">⚡ Pulse 测试平台</div>
      <el-menu router :default-active="$route.path" :default-openeds="['perf', 'res']" class="menu"
        background-color="#1f2937" text-color="#cbd5e1" active-text-color="#409eff">
        <el-menu-item index="/tasks">
          <el-icon><List /></el-icon>
          <span>任务看板</span>
        </el-menu-item>
        <el-menu-item index="/test-plans">
          <el-icon><Calendar /></el-icon>
          <span>测试计划</span>
        </el-menu-item>
        <el-menu-item index="/api-tests">
          <el-icon><Connection /></el-icon>
          <span>接口测试</span>
        </el-menu-item>
        <el-sub-menu index="perf">
          <template #title>
            <el-icon><Odometer /></el-icon>
            <span>性能测试</span>
          </template>
          <el-menu-item index="/plans">性能场景</el-menu-item>
        </el-sub-menu>
        <el-menu-item index="/ui-tests">
          <el-icon><Monitor /></el-icon>
          <span>UI 测试</span>
        </el-menu-item>
        <el-menu-item index="/defects">
          <el-icon><Warning /></el-icon>
          <span>缺陷管理</span>
        </el-menu-item>
        <el-sub-menu index="res">
          <template #title>
            <el-icon><Setting /></el-icon>
            <span>资源管理</span>
          </template>
          <el-menu-item index="/scripts">脚本管理</el-menu-item>
          <el-menu-item index="/environments">环境管理</el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="title">Pulse 测试平台（MVP）</span>
        <el-select v-model="executorType" size="small" class="exec-select" @change="onExecutorChange">
          <el-option label="模拟模式 · stub" value="stub" />
          <el-option label="真实压测 · injector" value="http-injector" />
        </el-select>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from './api'

const executorType = ref('stub')

async function loadMeta() {
  try {
    const meta = await api.getMeta()
    executorType.value = meta.executorType || 'stub'
  } catch {
    executorType.value = 'stub'
  }
}

async function onExecutorChange(type: string) {
  try {
    const meta = await api.switchExecutor(type)
    executorType.value = meta.executorType
    ElMessage.success(`已切换到 ${type === 'http-injector' ? '真实压测（injector）' : '模拟模式（stub）'}`)
  } catch (e: any) {
    ElMessage.error(e.message || '切换失败')
    const cur = await api.getMeta()
    executorType.value = cur.executorType || 'stub'
  }
}

onMounted(loadMeta)
</script>

<style scoped>
.layout {
  height: 100%;
}

.aside {
  background: #1f2937;
  display: flex;
  flex-direction: column;
}

.logo {
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  padding: 18px 20px;
  border-bottom: 1px solid #374151;
}

.menu {
  border-right: none;
  flex: 1;
}

.menu :deep(.el-menu-item-group__title) {
  color: #64748b;
  font-size: 12px;
  padding: 12px 20px 4px;
}

.header {
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
}

.header .title {
  font-size: 15px;
  font-weight: 600;
}

.exec-select {
  margin-left: 12px;
  width: 200px;
}

.main {
  padding: 20px;
}
</style>
