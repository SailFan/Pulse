<template>
  <div>
    <div class="page-toolbar">
      <h3>任务列表</h3>
      <el-button type="primary" @click="$router.push('/submit')">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>提交任务
      </el-button>
    </div>

    <el-table :data="tasks" v-loading="loading" stripe empty-text="暂无任务，点击右上角提交一个">
      <el-table-column prop="name" label="任务名" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="结果" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.assertionResult === 'PASS'" type="success" size="small">达标</el-tag>
          <el-tag v-else-if="row.assertionResult === 'FAIL'" type="danger" size="small">未达标</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column prop="concurrency" label="并发" width="80" />
      <el-table-column prop="durationSeconds" label="时长(s)" width="90" />
      <el-table-column label="进度" min-width="150">
        <template #default="{ row }">
          <el-progress
            :percentage="row.progress"
            :status="row.status === 'FAILED' ? 'exception' : row.status === 'SUCCESS' ? 'success' : undefined"
          />
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="180">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/tasks/${row.id}`)">详情</el-button>
          <el-button v-if="row.status === 'SUCCESS'" link type="success"
            @click="$router.push(`/tasks/${row.id}/report`)">报告</el-button>
          <el-button v-if="running(row.status)" link type="danger" @click="stop(row)">停止</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { TaskItem, TaskStatus } from '../types'

const tasks = ref<TaskItem[]>([])
const loading = ref(false)
let timer: number | undefined

const statusText = (s: string) =>
  (({ PENDING: '待排队', PREPARING: '准备中', RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消', TIMEOUT: '超时' }) as Record<string, string>)[s] || s

const statusType = (s: string): 'success' | 'danger' | 'warning' | 'primary' | 'info' =>
  (({ PENDING: 'info', PREPARING: 'info', RUNNING: 'primary', SUCCESS: 'success', FAILED: 'danger', CANCELED: 'info', TIMEOUT: 'warning' }) as Record<string, any>)[s] || 'info'

const running = (s: TaskStatus) => ['RUNNING', 'PENDING', 'PREPARING'].includes(s)

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

async function load() {
  loading.value = true
  try {
    tasks.value = await api.listTasks()
  } finally {
    loading.value = false
  }
}

async function stop(row: TaskItem) {
  await ElMessageBox.confirm(`确认停止任务「${row.name}」？`, '提示', { type: 'warning' })
  await api.stopTask(row.id)
  ElMessage.success('已发送停止指令')
  load()
}

onMounted(() => {
  load()
  timer = window.setInterval(() => {
    if (tasks.value.some((t) => running(t.status))) load()
  }, 2000)
})

onUnmounted(() => window.clearInterval(timer))
</script>
