<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <h3>{{ plan ? plan.name : '计划详情' }}</h3>
      <div>
        <el-button @click="$router.push('/plans')">返回计划列表</el-button>
        <el-button type="primary" @click="openRun">
          <el-icon style="margin-right: 4px"><VideoPlay /></el-icon>发起执行
        </el-button>
      </div>
    </div>

    <el-descriptions v-if="plan" :column="3" border style="margin-bottom: 16px">
      <el-descriptions-item label="脚本">{{ scriptName }}</el-descriptions-item>
      <el-descriptions-item label="环境">{{ envName }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ plan.status }}</el-descriptions-item>
      <el-descriptions-item label="阈值">{{ thresholdText }}</el-descriptions-item>
      <el-descriptions-item label="执行次数">{{ plan.runs.length }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ fmt(plan.createdAt) }}</el-descriptions-item>
      <el-descriptions-item label="描述">{{ plan.description || '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-card v-if="scriptDetail" style="margin-bottom: 16px">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>脚本：{{ scriptDetail.name }}（v{{ scriptDetail.currentVersion }} · {{ scriptDetail.lang }}）</span>
          <el-button size="small" type="primary" @click="openScriptEdit">编辑脚本</el-button>
        </div>
      </template>
      <pre class="script-preview">{{ scriptDetail.content }}</pre>
    </el-card>

    <template v-if="trend.length > 0">
      <el-card style="margin-bottom: 16px">
        <template #header>响应时间对比（多次执行）</template>
        <div ref="barEl" class="chart" />
      </el-card>
      <el-card style="margin-bottom: 16px">
        <template #header>吞吐 / 错误率趋势</template>
        <div ref="lineEl" class="chart" />
      </el-card>
    </template>
    <el-empty v-else-if="!loading" description="尚无成功执行，发起一次执行并完成后即可看到对比图" />

    <el-card>
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>执行历史</span>
          <el-radio-group v-model="sort" size="small">
            <el-radio-button label="desc">最新在前</el-radio-button>
            <el-radio-button label="asc">最早在前</el-radio-button>
          </el-radio-group>
        </div>
      </template>
      <el-table :data="sortedRuns" stripe empty-text="暂无执行记录">
        <el-table-column prop="name" label="执行名" min-width="160" show-overflow-tooltip />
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
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/tasks/${row.id}`)">详情</el-button>
            <el-button v-if="row.status === 'SUCCESS'" link type="success"
              @click="$router.push(`/tasks/${row.id}/report`)">报告</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="runVisible" title="发起执行" width="480px">
      <el-form :model="runForm" label-width="120px">
        <el-form-item label="执行名称" required>
          <el-input v-model="runForm.name" placeholder="如 第2轮" />
        </el-form-item>
        <el-form-item label="压力模型" required>
          <el-radio-group v-model="runForm.loadModel">
            <el-radio-button value="CONCURRENT">固定并发</el-radio-button>
            <el-radio-button value="RPS">目标 RPS</el-radio-button>
            <el-radio-button value="STEPS">阶梯加压</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="runForm.loadModel === 'CONCURRENT'">
          <el-form-item label="并发用户数" required>
            <el-input-number v-model="runForm.concurrency" :min="1" :max="1000000" :step="10" />
          </el-form-item>
          <el-form-item label="持续时长(秒)" required>
            <el-input-number v-model="runForm.durationSeconds" :min="1" :max="86400" :step="10" />
          </el-form-item>
          <el-form-item label="爬坡时长(秒)">
            <el-input-number v-model="runForm.rampSeconds" :min="0" :max="3600" :step="5" />
          </el-form-item>
        </template>
        <template v-else-if="runForm.loadModel === 'RPS'">
          <el-form-item label="目标 RPS" required>
            <el-input-number v-model="runForm.targetRps" :min="1" :max="1000000" :step="10" />
          </el-form-item>
          <el-form-item label="持续时长(秒)" required>
            <el-input-number v-model="runForm.durationSeconds" :min="1" :max="86400" :step="10" />
          </el-form-item>
          <el-form-item label="爬坡时长(秒)">
            <el-input-number v-model="runForm.rampSeconds" :min="0" :max="3600" :step="5" />
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="起始并发" required>
            <el-input-number v-model="runForm.concurrency" :min="1" :max="1000000" :step="10" />
          </el-form-item>
          <el-form-item label="每步增加" required>
            <el-input-number v-model="runForm.stepUsers" :min="1" :max="1000000" :step="10" />
          </el-form-item>
          <el-form-item label="每步时长(秒)" required>
            <el-input-number v-model="runForm.stepDurationSeconds" :min="1" :max="3600" :step="5" />
          </el-form-item>
          <el-form-item label="持续时长(秒)" required>
            <el-input-number v-model="runForm.durationSeconds" :min="1" :max="86400" :step="10" />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="runVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" :disabled="!runForm.name" @click="run">执行</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" :title="`编辑脚本（当前 v${scriptDetail?.currentVersion ?? '-'}）`" width="720px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="变更说明">
          <el-input v-model="editForm.changeNote" placeholder="本次改了什么（可选）" />
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="editForm.content" type="textarea" :rows="16" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!editForm.content" @click="saveScriptVersion">保存为新版本</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'
import type { EnvironmentItem, PlanDetail, ScriptDetail, ScriptItem, TrendPoint } from '../types'

const props = defineProps<{ id: string }>()
const router = useRouter()

const plan = ref<PlanDetail | null>(null)
const trend = ref<TrendPoint[]>([])
const scripts = ref<ScriptItem[]>([])
const environments = ref<EnvironmentItem[]>([])
const loading = ref(false)
const submitting = ref(false)
const runVisible = ref(false)
const scriptDetail = ref<ScriptDetail | null>(null)
const editVisible = ref(false)
const editForm = reactive({ content: '', changeNote: '' })

const barEl = ref<HTMLDivElement>()
const lineEl = ref<HTMLDivElement>()
let barChart: echarts.ECharts | null = null
let lineChart: echarts.ECharts | null = null

const runForm = reactive({
  name: '',
  loadModel: 'CONCURRENT',
  concurrency: 100,
  durationSeconds: 60,
  rampSeconds: 10,
  targetRps: 100,
  stepUsers: 100,
  stepDurationSeconds: 30
})

const sort = ref<'desc' | 'asc'>('desc')
const sortedRuns = computed(() => {
  const runs = plan.value?.runs || []
  return sort.value === 'asc' ? [...runs].reverse() : runs
})

const scriptName = computed(() =>
  plan.value ? scripts.value.find((s) => s.id === plan.value!.scriptId)?.name || plan.value.scriptId : '-'
)
const envName = computed(() => {
  if (!plan.value) return '-'
  const e = environments.value.find((x) => x.id === plan.value!.environmentId)
  return e ? `${e.name} (${e.type} · ${e.baseUrl})` : plan.value.environmentId
})

const thresholdText = computed(() => {
  if (!plan.value) return '-'
  const parts: string[] = []
  if (plan.value.targetP95 != null) parts.push(`p95 ≤ ${plan.value.targetP95}ms`)
  if (plan.value.targetErrorRate != null) parts.push(`错误率 ≤ ${(plan.value.targetErrorRate * 100).toFixed(2)}%`)
  return parts.length ? parts.join(' · ') : '未设置'
})

const statusText = (s: string) =>
  (({ PENDING: '待排队', PREPARING: '准备中', RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消', TIMEOUT: '超时' }) as Record<string, string>)[s] || s

const statusType = (s: string): any =>
  (({ PENDING: 'info', PREPARING: 'info', RUNNING: 'primary', SUCCESS: 'success', FAILED: 'danger', CANCELED: 'info', TIMEOUT: 'warning' }) as Record<string, any>)[s] || 'info'

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

async function load() {
  if (!plan.value) loading.value = true
  const [p, t, sc, env] = await Promise.all([
    api.getPlan(props.id),
    api.getPlanTrend(props.id),
    api.listScripts(),
    api.listEnvironments()
  ])
  plan.value = p
  trend.value = t
  scripts.value = sc
  environments.value = env
  try {
    scriptDetail.value = await api.getScript(p.scriptId)
  } catch {
    scriptDetail.value = null
  }
  loading.value = false
  await nextTick()
  renderCharts()
}

function renderCharts() {
  if (trend.value.length === 0) return
  const labels = trend.value.map((p, i) => `#${i + 1} 并发${p.concurrency}`)

  if (!barChart && barEl.value) barChart = echarts.init(barEl.value)
  if (barChart) {
    barChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['平均耗时', 'p95'] },
      grid: { left: 60, right: 20, top: 40, bottom: 40 },
      xAxis: { type: 'category', data: labels },
      yAxis: { type: 'value', name: 'ms' },
      series: [
        { name: '平均耗时', type: 'bar', data: trend.value.map((p) => +p.mean.toFixed(1)), itemStyle: { color: '#409eff' } },
        { name: 'p95', type: 'bar', data: trend.value.map((p) => +p.p95.toFixed(1)), itemStyle: { color: '#f56c6c' } }
      ]
    })
  }

  if (!lineChart && lineEl.value) lineChart = echarts.init(lineEl.value)
  if (lineChart) {
    lineChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['RPS', '错误率'] },
      grid: { left: 60, right: 60, top: 40, bottom: 40 },
      xAxis: { type: 'category', data: labels },
      yAxis: [
        { type: 'value', name: 'RPS' },
        { type: 'value', name: '错误率(%)', axisLabel: { formatter: '{value}%' } }
      ],
      series: [
        { name: 'RPS', type: 'line', smooth: true, data: trend.value.map((p) => +p.rps.toFixed(1)) },
        {
          name: '错误率', type: 'line', smooth: true, yAxisIndex: 1,
          data: trend.value.map((p) => +(p.errorRate * 100).toFixed(2))
        }
      ]
    })
  }
}

function openScriptEdit() {
  if (!scriptDetail.value) return
  Object.assign(editForm, { content: scriptDetail.value.content, changeNote: '' })
  editVisible.value = true
}

async function saveScriptVersion() {
  if (!scriptDetail.value) return
  try {
    await api.createScriptVersion(scriptDetail.value.id, { content: editForm.content, changeNote: editForm.changeNote })
    ElMessage.success('已保存为新版本')
    editVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  }
}

function openRun() {
  Object.assign(runForm, {
    name: `第${(plan.value?.runs.length || 0) + 1}轮`,
    loadModel: 'CONCURRENT',
    concurrency: 100,
    durationSeconds: 60,
    rampSeconds: 10,
    targetRps: 100,
    stepUsers: 100,
    stepDurationSeconds: 30
  })
  runVisible.value = true
}

async function run() {
  submitting.value = true
  try {
    const payload: any = {
      name: runForm.name,
      loadModel: runForm.loadModel,
      durationSeconds: runForm.durationSeconds,
      rampSeconds: runForm.rampSeconds
    }
    if (runForm.loadModel === 'RPS') {
      payload.concurrency = runForm.targetRps
      payload.targetRps = runForm.targetRps
    } else if (runForm.loadModel === 'STEPS') {
      payload.concurrency = runForm.concurrency
      payload.stepUsers = runForm.stepUsers
      payload.stepDurationSeconds = runForm.stepDurationSeconds
    } else {
      payload.concurrency = runForm.concurrency
    }
    const task = await api.runPlan(props.id, payload)
    ElMessage.success('执行已提交')
    runVisible.value = false
    router.push(`/tasks/${task.id}`)
  } catch (e: any) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

const onResize = () => {
  barChart?.resize()
  lineChart?.resize()
}

onMounted(() => {
  load()
  window.addEventListener('resize', onResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  barChart?.dispose()
  lineChart?.dispose()
})
</script>

<style scoped>
.chart {
  width: 100%;
  height: 320px;
}

.script-preview {
  background: #0f172a;
  color: #e2e8f0;
  padding: 14px;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.6;
  max-height: 260px;
  overflow: auto;
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
