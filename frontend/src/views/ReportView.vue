<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <h3>压测报告</h3>
      <el-button @click="$router.push(`/tasks/${id}`)">返回任务详情</el-button>
    </div>

    <div v-if="report" class="metric-grid" style="margin-bottom: 16px">
      <div class="metric"><div class="label">总请求</div><div class="value">{{ report.totalRequests }}</div></div>
      <div class="metric"><div class="label">成功率</div><div class="value">{{ successRate }}</div></div>
      <div class="metric"><div class="label">错误率</div><div class="value">{{ (report.errorRate * 100).toFixed(2) }}%</div></div>
      <div class="metric"><div class="label">平均耗时</div><div class="value">{{ report.meanResponseTime?.toFixed(1) }} ms</div></div>
      <div class="metric"><div class="label">p95</div><div class="value">{{ report.p95?.toFixed(1) }} ms</div></div>
      <div class="metric"><div class="label">RPS</div><div class="value">{{ report.rps.toFixed(1) }}</div></div>
    </div>

    <el-alert v-if="report?.summaryText" :title="report.summaryText" type="success" :closable="false"
      style="margin-bottom: 16px" />

    <el-card v-if="report?.errors && report.errors.length > 0" style="margin-bottom: 16px">
      <template #header>失败请求明细</template>
      <el-table :data="report.errors" size="small" stripe>
        <el-table-column label="分类" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="catType(row.category)">{{ catText(row.category) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="requestName" label="请求" min-width="150" show-overflow-tooltip />
        <el-table-column prop="statusCode" label="状态码" width="90" />
        <el-table-column prop="message" label="错误信息" min-width="200" show-overflow-tooltip />
        <el-table-column prop="count" label="次数" width="80" />
      </el-table>
    </el-card>

    <el-card v-if="report?.errorTimeSeries && report.errorTimeSeries.length > 0" style="margin-bottom: 16px">
      <template #header>错误随时间曲线</template>
      <div ref="errChartEl" class="chart" />
    </el-card>

    <el-card v-if="timeSeries.length > 0" style="margin-bottom: 16px">
      <template #header>执行过程时序（每秒）</template>
      <div ref="timeChartEl" class="chart" />
    </el-card>

    <el-card v-if="injectorMetrics.length > 0" style="margin-bottom: 16px">
      <template #header>Injector 资源（压测机，判断是否先到瓶颈）</template>
      <div ref="injChartEl" class="chart" />
    </el-card>

    <el-card v-if="appMetrics.length > 0" style="margin-bottom: 16px">
      <template #header>被测系统指标</template>
      <div ref="sysChartEl" class="chart" />
    </el-card>

    <el-card v-if="report" style="margin-bottom: 16px">
      <template #header>响应时间分位</template>
      <div ref="chartEl" class="chart" />
    </el-card>

    <el-card>
      <template #header>原生报告</template>
      <iframe :src="reportUrl" class="report-frame" title="报告" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'
import type { ReportItem, SystemMetricSeries, TimeSeriesPoint } from '../types'

const props = defineProps<{ id: string }>()

const report = ref<ReportItem | null>(null)
const timeSeries = ref<TimeSeriesPoint[]>([])
const systemMetrics = ref<SystemMetricSeries[]>([])
const loading = ref(false)
const chartEl = ref<HTMLDivElement>()
const timeChartEl = ref<HTMLDivElement>()
const sysChartEl = ref<HTMLDivElement>()
const injChartEl = ref<HTMLDivElement>()
const errChartEl = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null
let timeChart: echarts.ECharts | null = null
let sysChart: echarts.ECharts | null = null
let injChart: echarts.ECharts | null = null
let errChart: echarts.ECharts | null = null

const reportUrl = computed(() => api.reportHtmlUrl(props.id))
const successRate = computed(() =>
  report.value ? ((1 - report.value.errorRate) * 100).toFixed(2) + '%' : '-'
)
const catText = (c: string) =>
  (({ CLIENT_4XX: '4xx', SERVER_5XX: '5xx', CONNECT_TIMEOUT: '连接超时', CONNECTION: '连接失败', RESPONSE_TIMEOUT: '响应超时', ASSERTION: '断言失败', OTHER: '其他' }) as Record<string, string>)[c] || c
const catType = (c: string): any =>
  (({ CLIENT_4XX: 'warning', SERVER_5XX: 'danger', CONNECT_TIMEOUT: 'danger', CONNECTION: 'danger', RESPONSE_TIMEOUT: 'warning', ASSERTION: 'info', OTHER: 'info' }) as Record<string, any>)[c] || 'info'

const injectorMetrics = computed(() =>
  systemMetrics.value.filter((m) => m.metric.startsWith('injector.'))
)
const appMetrics = computed(() =>
  systemMetrics.value.filter((m) => !m.metric.startsWith('injector.'))
)

function renderChart() {
  if (!report.value) return
  const r = report.value
  const cats = ['min', 'mean', 'p50', 'p90', 'p95', 'p99', 'max']
  const vals = [
    r.minResponseTime ?? 0,
    r.meanResponseTime ?? 0,
    r.p50 ?? 0,
    r.p90 ?? 0,
    r.p95 ?? 0,
    r.p99 ?? 0,
    r.maxResponseTime ?? 0
  ].map((v) => +v.toFixed(1))

  if (!chart && chartEl.value) chart = echarts.init(chartEl.value)
  chart?.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 90, right: 70, top: 20, bottom: 30 },
    xAxis: { type: 'value', name: 'ms' },
    yAxis: { type: 'category', data: cats },
    series: [
      {
        type: 'bar',
        data: vals,
        barMaxWidth: 28,
        itemStyle: { color: '#409eff', borderRadius: [0, 4, 4, 0] },
        label: { show: true, position: 'right', formatter: '{c} ms' }
      }
    ]
  })
}

function renderTimeChart() {
  if (timeSeries.value.length === 0) return
  const seqs = timeSeries.value.map((p) => String(p.seq))
  if (!timeChart && timeChartEl.value) timeChart = echarts.init(timeChartEl.value)
  timeChart?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['RPS', '活跃并发', '延迟'] },
    grid: { left: 60, right: 60, top: 40, bottom: 40 },
    xAxis: { type: 'category', data: seqs, name: '秒' },
    yAxis: [
      { type: 'value', name: 'RPS / 并发' },
      { type: 'value', name: '延迟(ms)' }
    ],
    series: [
      { name: 'RPS', type: 'line', smooth: true, data: timeSeries.value.map((p) => +p.rps.toFixed(1)) },
      { name: '活跃并发', type: 'line', smooth: true, data: timeSeries.value.map((p) => p.activeUsers) },
      { name: '延迟', type: 'line', smooth: true, yAxisIndex: 1, data: timeSeries.value.map((p) => +p.latencyMs.toFixed(1)) }
    ]
  })
}

function renderErrorChart() {
  const ts = report.value?.errorTimeSeries || []
  if (ts.length === 0) return
  const byCat = new Map<string, Map<number, number>>()
  for (const p of ts) {
    if (!byCat.has(p.category)) byCat.set(p.category, new Map())
    byCat.get(p.category)!.set(p.seq, p.count)
  }
  const seqs = [...new Set(ts.map((p) => p.seq))].sort((a, b) => a - b)
  const categories = [...byCat.keys()]
  if (!errChart && errChartEl.value) errChart = echarts.init(errChartEl.value)
  errChart?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: categories.map(catText) },
    grid: { left: 60, right: 30, top: 40, bottom: 40 },
    xAxis: { type: 'category', data: seqs.map(String), name: '秒' },
    yAxis: { type: 'value', name: '错误数' },
    series: categories.map((cat) => ({
      name: catText(cat),
      type: 'line',
      smooth: true,
      data: seqs.map((s) => byCat.get(cat)!.get(s) ?? 0)
    }))
  })
}

function renderSeriesChart(el: HTMLDivElement | undefined, chart: echarts.ECharts | null,
  series: SystemMetricSeries[], stripPrefix = false): echarts.ECharts | null {
  if (series.length === 0) return chart
  const seqs = series[0].points.map((p) => String(p.seq))
  if (!chart && el) chart = echarts.init(el)
  chart?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: series.map((m) => (stripPrefix ? m.metric.replace(/^injector\./, '') : m.metric)) },
    grid: { left: 60, right: 30, top: 40, bottom: 40 },
    xAxis: { type: 'category', data: seqs, name: '秒' },
    yAxis: { type: 'value' },
    series: series.map((m) => ({
      name: stripPrefix ? m.metric.replace(/^injector\./, '') : m.metric,
      type: 'line',
      smooth: true,
      data: m.points.map((p) => +p.value.toFixed(2))
    }))
  })
  return chart
}

const onResize = () => {
  chart?.resize()
  timeChart?.resize()
  sysChart?.resize()
  injChart?.resize()
  errChart?.resize()
}

onMounted(async () => {
  window.addEventListener('resize', onResize)
  loading.value = true
  try {
    report.value = await api.getReport(props.id)
    timeSeries.value = await api.getReportTimeSeries(props.id)
    systemMetrics.value = await api.getReportSystemMetrics(props.id)
    await nextTick()
    renderChart()
    renderTimeChart()
    renderErrorChart()
    injChart = renderSeriesChart(injChartEl.value, injChart, injectorMetrics.value, true)
    sysChart = renderSeriesChart(sysChartEl.value, sysChart, appMetrics.value, false)
  } catch (e: any) {
    ElMessage.error(e.message || '报告加载失败')
  } finally {
    loading.value = false
  }
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
  timeChart?.dispose()
  sysChart?.dispose()
  injChart?.dispose()
  errChart?.dispose()
})
</script>

<style scoped>
.metric-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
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

.chart {
  width: 100%;
  height: 320px;
}

.report-frame {
  width: 100%;
  height: 70vh;
  border: none;
}
</style>
