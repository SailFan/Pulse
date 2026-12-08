<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <h3>{{ task ? task.name : '任务详情' }}</h3>
      <div>
        <el-button v-if="task && task.status === 'SUCCESS'" type="success"
          @click="$router.push(`/tasks/${id}/report`)">查看报告</el-button>
        <el-button v-if="task && running(task.status)" type="danger" @click="stop">停止任务</el-button>
      </div>
    </div>

    <el-descriptions v-if="task" :column="3" border style="margin-bottom: 16px">
      <el-descriptions-item label="状态">
        <el-tag :type="statusType(task.status)">{{ statusText(task.status) }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="并发">{{ task.concurrency }}</el-descriptions-item>
      <el-descriptions-item label="持续/爬坡">{{ task.durationSeconds }}s / {{ task.rampSeconds }}s</el-descriptions-item>
      <el-descriptions-item label="脚本版本">v{{ task.scriptVersion ?? 1 }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ fmt(task.createdAt) }}</el-descriptions-item>
      <el-descriptions-item label="开始时间">{{ fmt(task.startedAt) }}</el-descriptions-item>
      <el-descriptions-item label="结束时间">{{ fmt(task.finishedAt) }}</el-descriptions-item>
      <el-descriptions-item label="结果">
        <el-tag v-if="task.assertionResult === 'PASS'" type="success" size="small">达标</el-tag>
        <el-tag v-else-if="task.assertionResult === 'FAIL'" type="danger" size="small">未达标</el-tag>
        <span v-else>-</span>
      </el-descriptions-item>
    </el-descriptions>

    <div v-if="task" style="margin-bottom: 16px">
      <el-progress
        :percentage="task.progress"
        :status="task.status === 'FAILED' ? 'exception' : task.status === 'SUCCESS' ? 'success' : undefined"
      />
    </div>

    <el-alert v-if="task && task.failureReason" :title="`失败原因：${task.failureReason}`" type="error"
      :closable="false" style="margin-bottom: 16px" />

    <el-alert v-if="task && task.assertionResult === 'FAIL'" :title="task.assertionSummary || '未达标'" type="warning"
      :closable="false" style="margin-bottom: 16px" />

    <el-card v-if="metrics" style="margin-bottom: 16px">
      <template #header>关键指标</template>
      <div class="metric-grid">
        <div class="metric"><div class="label">总请求</div><div class="value">{{ metrics.totalRequests }}</div></div>
        <div class="metric"><div class="label">成功率</div><div class="value">{{ successRate }}</div></div>
        <div class="metric"><div class="label">平均耗时</div><div class="value">{{ metrics.meanResponseTime?.toFixed(1) }} ms</div></div>
        <div class="metric"><div class="label">p95</div><div class="value">{{ metrics.p95?.toFixed(1) }} ms</div></div>
        <div class="metric"><div class="label">RPS</div><div class="value">{{ metrics.rps.toFixed(1) }}</div></div>
      </div>
    </el-card>

    <el-card>
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>执行日志</span>
          <el-button size="small" @click="loadLogs">刷新</el-button>
        </div>
      </template>
      <pre class="log">{{ logs || '暂无日志' }}</pre>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { ReportItem, TaskItem, TaskStatus } from '../types'

const props = defineProps<{ id: string }>()

const task = ref<TaskItem | null>(null)
const logs = ref('')
const metrics = ref<ReportItem | null>(null)
const loading = ref(false)
let timer: number | undefined

const running = (s: TaskStatus) => ['RUNNING', 'PENDING', 'PREPARING'].includes(s)

const statusText = (s: string) =>
  (({ PENDING: '待排队', PREPARING: '准备中', RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消', TIMEOUT: '超时' }) as Record<string, string>)[s] || s

const statusType = (s: string): any =>
  (({ PENDING: 'info', PREPARING: 'info', RUNNING: 'primary', SUCCESS: 'success', FAILED: 'danger', CANCELED: 'info', TIMEOUT: 'warning' }) as Record<string, any>)[s] || 'info'

const successRate = computed(() =>
  metrics.value ? ((1 - metrics.value.errorRate) * 100).toFixed(2) + '%' : '-'
)

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

async function load() {
  if (!task.value) loading.value = true
  task.value = await api.getTask(props.id)
  loading.value = false
}

async function loadLogs() {
  logs.value = await api.getTaskLogs(props.id, 300)
}

async function loadMetrics() {
  try {
    metrics.value = await api.getReport(props.id)
  } catch {
    metrics.value = null
  }
}

async function stop() {
  await ElMessageBox.confirm('确认停止该任务？', '提示', { type: 'warning' })
  await api.stopTask(props.id)
  ElMessage.success('已发送停止指令')
  load()
}

async function tick() {
  await load()
  await loadLogs()
  if (task.value?.status === 'SUCCESS') await loadMetrics()
}

onMounted(async () => {
  await tick()
  timer = window.setInterval(() => {
    if (task.value && running(task.value.status)) tick()
  }, 1500)
})

onUnmounted(() => window.clearInterval(timer))
</script>

<style scoped>
.log {
  background: #0f172a;
  color: #e2e8f0;
  padding: 14px;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.6;
  max-height: 420px;
  overflow: auto;
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
}

.metric {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 12px 14px;
}

.metric .label {
  font-size: 12px;
  color: #6b7280;
}

.metric .value {
  font-size: 20px;
  font-weight: 600;
  margin-top: 4px;
}
</style>
