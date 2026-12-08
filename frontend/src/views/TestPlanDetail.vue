<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <h3>{{ detail ? detail.name : '测试计划详情' }}</h3>
      <div>
        <el-button @click="$router.push('/test-plans')">返回列表</el-button>
        <el-button v-if="supportsSchedule" type="warning" plain @click="openSchedule">
          <el-icon style="margin-right: 4px"><Timer /></el-icon>定时任务
        </el-button>
        <el-button type="primary" :disabled="!detail || detail.items.length === 0" @click="openRun">
          <el-icon style="margin-right: 4px"><VideoPlay /></el-icon>执行计划
        </el-button>
      </div>
    </div>

    <el-descriptions v-if="detail" :column="4" border style="margin-bottom: 16px">
      <el-descriptions-item label="类型">{{ planTypeText(detail.planType) }}</el-descriptions-item>
      <el-descriptions-item label="计划项">{{ detail.items.length }}</el-descriptions-item>
      <el-descriptions-item label="定时任务">
        <el-tag v-if="detail.scheduleEnabled" type="success" size="small">运行中</el-tag>
        <span v-else>未启用</span>
        <span v-if="detail.scheduleEnabled" class="cron">{{ detail.scheduleCron }}</span>
      </el-descriptions-item>
      <el-descriptions-item label="上次定时">{{ detail.lastTriggeredAt ? fmt(detail.lastTriggeredAt) : '-' }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ fmt(detail.createdAt) }}</el-descriptions-item>
      <el-descriptions-item label="描述" :span="3">{{ detail.description || '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-card>
      <template #header>关联的测试项</template>
      <el-table :data="detail?.items || []" stripe empty-text="暂无关联场景">
        <el-table-column label="顺序" width="80">
          <template #default="{ row }">{{ row.seq + 1 }}</template>
        </el-table-column>
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="row.itemType === 'PERF' ? 'primary' : 'info'">{{ itemTypeText(row.itemType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="refName" label="关联项" min-width="220" show-overflow-tooltip />
      </el-table>
    </el-card>

    <el-card style="margin-top: 16px">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>执行结果</span>
          <div style="display: flex; gap: 8px">
            <el-button size="small" type="danger" plain :disabled="selectedResults.length === 0" @click="batchDelete">
              删除选中({{ selectedResults.length }})
            </el-button>
            <el-button size="small" type="primary" :disabled="!detail || detail.taskResults.length === 0" @click="openAi">
              <el-icon style="margin-right: 4px"><MagicStick /></el-icon>{{ selectedResults.length ? 'AI 分析选中' : 'AI 分析全部' }}
            </el-button>
          </div>
        </div>
      </template>
      <el-table :data="detail?.taskResults || []" stripe empty-text="暂无执行结果，点击右上角执行计划"
        @selection-change="onSelectionChange">
        <el-table-column type="selection" width="45" />
        <el-table-column prop="taskName" label="执行名" min-width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.assertionResult === 'PASS'" type="success" size="small">达标</el-tag>
            <el-tag v-else-if="row.assertionResult === 'FAIL'" type="danger" size="small">未达标</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="concurrency" label="并发" width="70" />
        <el-table-column label="总请求" width="100">
          <template #default="{ row }">{{ fmtInt(row.totalRequests) }}</template>
        </el-table-column>
        <el-table-column label="RPS" width="80">
          <template #default="{ row }">{{ fmtNum(row.rps) }}</template>
        </el-table-column>
        <el-table-column label="平均(ms)" width="90">
          <template #default="{ row }">{{ fmtNum(row.meanResponseTime) }}</template>
        </el-table-column>
        <el-table-column label="p50(ms)" width="90">
          <template #default="{ row }">{{ fmtNum(row.p50) }}</template>
        </el-table-column>
        <el-table-column label="p95(ms)" width="90">
          <template #default="{ row }">{{ fmtNum(row.p95) }}</template>
        </el-table-column>
        <el-table-column label="p99(ms)" width="90">
          <template #default="{ row }">{{ fmtNum(row.p99) }}</template>
        </el-table-column>
        <el-table-column label="错误率" width="90">
          <template #default="{ row }">{{ row.errorRate != null ? (row.errorRate * 100).toFixed(2) + '%' : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/tasks/${row.taskId}`)">详情</el-button>
            <el-button v-if="row.status === 'SUCCESS'" link type="success"
              @click="$router.push(`/tasks/${row.taskId}/report`)">报告</el-button>
            <el-button link type="danger" @click="delOne(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="runVisible" title="执行测试计划" width="520px">
      <el-form :model="runForm" label-width="120px">
        <el-form-item v-if="needsEnv" label="执行环境" required>
          <el-select v-model="runForm.environmentId" placeholder="接口 / UI 计划必须选择环境" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
        <template v-if="hasPerf">
          <el-form-item label="压力模型" required>
            <el-radio-group v-model="runForm.loadModel">
              <el-radio-button value="CONCURRENT">固定并发</el-radio-button>
              <el-radio-button value="RPS">目标 RPS</el-radio-button>
              <el-radio-button value="STEPS">阶梯加压</el-radio-button>
            </el-radio-group>
          </el-form-item>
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
        <div v-else class="hint">该计划不含性能场景，压力参数不生效；执行将运行接口集合 / 触发 UI 用例。</div>
      </el-form>
      <template #footer>
        <el-button @click="runVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="run">执行</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="scheduleVisible" :title="`定时任务 - ${detail?.name || ''}`" width="560px">
      <el-form label-width="90px">
        <el-form-item label="启用定时">
          <el-switch v-model="scheduleForm.enabled" />
        </el-form-item>
        <el-form-item label="Cron">
          <el-input v-model="scheduleForm.cron" placeholder="如 0 2 * * *" :disabled="!scheduleForm.enabled" />
          <div class="hint">Spring 5 段表达式：分 时 日 月 周。仅接口 / UI 类型计划可启用。</div>
        </el-form-item>
        <el-form-item label="快捷">
          <div class="presets">
            <el-button size="small" @click="scheduleForm.cron = '* * * * *'">每分钟</el-button>
            <el-button size="small" @click="scheduleForm.cron = '0 * * * *'">每小时</el-button>
            <el-button size="small" @click="scheduleForm.cron = '0 2 * * *'">每天 02:00</el-button>
            <el-button size="small" @click="scheduleForm.cron = '0 9 * * 1-5'">工作日 09:00</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="scheduleVisible = false">取消</el-button>
        <el-button type="primary" @click="saveSchedule">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="aiVisible" title="AI 分析" width="760px">
      <el-form label-width="80px">
        <el-form-item label="AI 凭证">
          <el-select v-model="aiCredentialId" placeholder="选择 AI 凭证（Kimi）" style="width: 100%">
            <el-option v-for="c in aiCredentials" :key="c.id" :label="`${c.name}（${c.model || c.credentialType}）`" :value="c.id" />
          </el-select>
          <div v-if="aiCredentials.length === 0" style="font-size: 12px; color: #909399; margin-top: 4px">
            暂无凭证，请到「公共资源 → 凭证管理」创建，填 AI 路径 + 密钥 + 模型
          </div>
        </el-form-item>
      </el-form>
      <div v-if="aiLoading" style="text-align: center; padding: 24px; color: #909399">AI 分析中，请稍候…</div>
      <pre v-else-if="aiResult" class="ai-result">{{ aiResult }}</pre>
      <template #footer>
        <el-button @click="aiVisible = false">关闭</el-button>
        <el-button type="primary" :loading="aiLoading" :disabled="!aiCredentialId" @click="runAi">开始分析</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { CredentialItem, EnvironmentItem, TestPlanDetail, TestPlanResult } from '../types'

const props = defineProps<{ id: string }>()
const router = useRouter()

const detail = ref<TestPlanDetail | null>(null)
const loading = ref(false)
const submitting = ref(false)
const runVisible = ref(false)

const runForm = reactive({ loadModel: 'CONCURRENT', concurrency: 100, durationSeconds: 60, rampSeconds: 10, environmentId: undefined as string | undefined })

const environments = ref<EnvironmentItem[]>([])
const needsEnv = computed(() => ['API', 'UI', 'MIXED'].includes(detail.value?.planType || ''))
const hasPerf = computed(() => (detail.value?.items || []).some((i) => i.itemType === 'PERF'))
const supportsSchedule = computed(() => ['API', 'UI', 'MIXED'].includes(detail.value?.planType || ''))

const scheduleVisible = ref(false)
const scheduleForm = reactive({ enabled: false, cron: '0 2 * * *' })

const aiVisible = ref(false)
const aiCredentialId = ref('')
const aiCredentials = ref<CredentialItem[]>([])
const aiLoading = ref(false)
const aiResult = ref('')

const itemTypeText = (t: string) =>
  (({ PERF: '性能场景', API: '接口用例', UI: 'UI 用例' }) as Record<string, string>)[t] || t
const planTypeText = (t?: string) =>
  (({ PERF: '性能', API: '接口', UI: 'UI', MIXED: '混合', EMPTY: '空' }) as Record<string, string>)[t || ''] || t || '-'

const statusText = (s: string) =>
  (({ PENDING: '待排队', PREPARING: '准备中', RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败', CANCELED: '已取消', TIMEOUT: '超时' }) as Record<string, string>)[s] || s
const statusType = (s: string): any =>
  (({ PENDING: 'info', PREPARING: 'info', RUNNING: 'primary', SUCCESS: 'success', FAILED: 'danger', CANCELED: 'info', TIMEOUT: 'warning' }) as Record<string, any>)[s] || 'info'

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')
const fmtNum = (v?: number) => (v == null ? '-' : v.toFixed(1))
const fmtInt = (v?: number) => (v == null ? '-' : v.toLocaleString('zh-CN'))

async function load() {
  loading.value = true
  try {
    detail.value = await api.getTestPlan(props.id)
  } finally {
    loading.value = false
  }
}

async function openRun() {
  if (needsEnv.value && environments.value.length === 0) {
    environments.value = await api.listEnvironments()
  }
  runForm.environmentId = detail.value?.environmentId || environments.value[0]?.id
  runVisible.value = true
}

async function run() {
  submitting.value = true
  try {
    if (needsEnv.value && !runForm.environmentId) {
      ElMessage.warning('请选择执行环境')
      return
    }
    const tasks = await api.runTestPlan(props.id, { ...runForm })
    if (tasks.length > 0) {
      ElMessage.success(`已提交 ${tasks.length} 个性能执行任务`)
    } else if (needsEnv.value) {
      ElMessage.success('已执行接口集合 / 触发 UI 用例')
    } else {
      ElMessage.success('执行已提交')
    }
    runVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '执行失败')
  } finally {
    submitting.value = false
  }
}

function openSchedule() {
  scheduleForm.enabled = !!detail.value?.scheduleEnabled
  scheduleForm.cron = detail.value?.scheduleCron || '0 2 * * *'
  scheduleVisible.value = true
}

async function saveSchedule() {
  try {
    await api.scheduleTestPlan(props.id, {
      enabled: scheduleForm.enabled,
      cron: scheduleForm.enabled ? scheduleForm.cron : undefined
    })
    ElMessage.success(scheduleForm.enabled ? '定时任务已保存' : '定时任务已关闭')
    scheduleVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '保存失败')
  }
}

const selectedResults = ref<TestPlanResult[]>([])
function onSelectionChange(rows: TestPlanResult[]) {
  selectedResults.value = rows
}

async function delOne(row: TestPlanResult) {
  await ElMessageBox.confirm(`确认删除执行结果「${row.taskName}」？`, '提示', { type: 'warning' })
  await api.deleteTask(row.taskId)
  ElMessage.success('已删除')
  load()
}

async function batchDelete() {
  if (selectedResults.value.length === 0) return
  await ElMessageBox.confirm(`确认删除选中的 ${selectedResults.value.length} 条执行结果？`, '提示', { type: 'warning' })
  for (const r of [...selectedResults.value]) {
    await api.deleteTask(r.taskId)
  }
  ElMessage.success('已删除')
  selectedResults.value = []
  load()
}

async function openAi() {
  aiVisible.value = true
  aiResult.value = ''
  if (aiCredentials.value.length === 0) {
    try {
      aiCredentials.value = await api.listCredentials()
    } catch {
      // ignore
    }
  }
}

async function runAi() {
  if (!aiCredentialId.value) return
  aiLoading.value = true
  aiResult.value = ''
  try {
    const taskIds = selectedResults.value.map((r) => r.taskId)
    const r = await api.aiAnalyzeTestPlan(props.id, aiCredentialId.value, taskIds.length ? taskIds : undefined)
    aiResult.value = r.analysis
  } catch (e: any) {
    ElMessage.error(e.message || 'AI 分析失败')
  } finally {
    aiLoading.value = false
  }
}

let timer: number | undefined
const hasRunning = () =>
  (detail.value?.taskResults || []).some((t) => ['RUNNING', 'PENDING', 'PREPARING'].includes(t.status))

onMounted(() => {
  load()
  timer = window.setInterval(() => { if (hasRunning()) load() }, 3000)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<style scoped>
.ai-result {
  background: #f8fafc;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 14px;
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  max-height: 420px;
  overflow: auto;
  margin: 0;
}
.cron {
  margin-left: 6px;
  color: #909399;
  font-size: 12px;
}
.hint {
  font-size: 12px;
  color: #909399;
}
.presets {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
</style>
