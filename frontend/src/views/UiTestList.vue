<template>
  <div>
    <div class="page-toolbar">
      <h3>UI 测试</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建 UI 用例
      </el-button>
    </div>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px"
      title="两种执行方式：外部 CI（Webhook 触发 + 回调）或平台 Runner（Playwright 独立节点，平台轮询结果与截图）；都可被定时任务触发。" />

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无 UI 用例，点击右上角新建">
      <el-table-column prop="name" label="用例名" min-width="170" show-overflow-tooltip />
      <el-table-column label="浏览器" width="100" />
      <el-table-column label="执行方式" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.executorType === 'RUNNER' ? 'success' : 'info'">
            {{ row.executorType === 'RUNNER' ? '平台 Runner' : '外部 CI' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="stepCount" label="步骤数" width="80" />
      <el-table-column label="执行节点" width="130">
        <template #default="{ row }">
          <template v-if="row.executorType === 'RUNNER'">
            <el-tag size="small" type="success">{{ runnerName(row.runnerId) }}</el-tag>
          </template>
          <template v-else>
            <el-tag size="small" :type="row.ciEnabled ? 'success' : 'info'">
              {{ row.ciEnabled ? 'CI 已配置' : '未配置 CI' }}
            </el-tag>
          </template>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
      <el-table-column label="更新时间" width="170">
        <template #default="{ row }">{{ fmt(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="success" @click="openTrigger(row)">触发</el-button>
          <el-button link type="info" @click="openHistory(row)">记录</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="form.id ? '编辑 UI 用例' : '新建 UI 用例'" width="1040px" top="5vh">
      <el-form label-width="80px">
        <el-form-item label="用例名" required>
          <el-input v-model="form.name" placeholder="如 登录-下单主流程" />
        </el-form-item>
      </el-form>

      <div class="steps-head">
        <div>
          <span>步骤编排</span>
          <span class="steps-sub">一行一个动作，由 Playwright 执行；选择器和值都支持 {{变量}}</span>
        </div>
        <div>
          <el-button size="small" @click="clearSteps">清空</el-button>
          <el-button size="small" type="primary" plain @click="addStep">+ 添加步骤</el-button>
        </div>
      </div>
      <el-table :data="steps" size="small" border empty-text="暂无步骤，点击「添加步骤」开始">
        <el-table-column label="#" width="45">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="动作" width="165">
          <template #default="{ row }">
            <el-select v-model="row.action" size="small" style="width: 100%">
              <el-option label="打开页面 goto" value="goto" />
              <el-option label="点击 click" value="click" />
              <el-option label="输入 fill" value="fill" />
              <el-option label="下拉选择 select" value="select" />
              <el-option label="断言文本 assertText" value="assertText" />
              <el-option label="断言可见 assertVisible" value="assertVisible" />
              <el-option label="等待 wait" value="wait" />
              <el-option label="上传文件 upload" value="upload" />
              <el-option label="执行 JS" value="js" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="选择器 / 路径" min-width="200">
          <template #default="{ row }">
            <el-input v-model="row.selector" size="small" :placeholder="selectorPlaceholder(row)" />
          </template>
        </el-table-column>
        <el-table-column label="值" min-width="170">
          <template #default="{ row }">
            <el-input v-model="row.value" size="small" :placeholder="valuePlaceholder(row)" />
          </template>
        </el-table-column>
        <el-table-column label="超时(ms)" width="100">
          <template #default="{ row }">
            <el-input-number v-model="row.timeout" size="small" :min="0" :step="500"
              controls-position="right" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260">
          <template #default="{ $index }">
            <el-button link size="small" :disabled="$index === 0" @click="moveStep($index, -1)">上移</el-button>
            <el-button link size="small" :disabled="$index === steps.length - 1" @click="moveStep($index, 1)">下移</el-button>
            <el-button link size="small" @click="duplicateStep($index)">复制</el-button>
            <el-button link size="small" type="success" :loading="debugLoading" @click="debugRun($index + 1)">试到此</el-button>
            <el-button link size="small" type="danger" @click="steps.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-collapse style="margin-top: 10px">
        <el-collapse-item title="步骤 JSON 预览（执行时发给 Runner 的内容）">
          <pre class="steps-json">{{ stepsJsonPreview }}</pre>
        </el-collapse-item>
      </el-collapse>

      <el-collapse v-model="advancedOpen" style="margin-top: 10px">
        <el-collapse-item name="advanced">
          <template #title>
            <span>高级设置</span>
            <span class="adv-summary">{{ advancedSummary }}</span>
          </template>
          <el-form label-width="90px">
            <el-form-item label="执行方式">
              <el-radio-group v-model="form.executorType">
                <el-radio-button value="RUNNER">平台 Runner</el-radio-button>
                <el-radio-button value="CI">外部 CI</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item v-if="form.executorType === 'RUNNER'" label="Runner">
              <el-select v-model="form.runnerId" clearable placeholder="不选则自动选择在线 Runner" style="width: 100%">
                <el-option v-for="r in runners" :key="r.id" :label="`${r.name}（${r.status}）`" :value="r.id" />
              </el-select>
              <div v-if="runners.length === 0" class="hint">暂无 Runner，请到「公共资源 → UI Runner 管理」注册</div>
            </el-form-item>
            <el-form-item label="浏览器">
              <el-radio-group v-model="form.browser">
                <el-radio-button value="chrome">Chrome</el-radio-button>
                <el-radio-button value="firefox">Firefox</el-radio-button>
                <el-radio-button value="webkit">WebKit</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="变量">
              <el-input v-model="form.variables" type="textarea" :rows="3"
                placeholder='JSON，如 {"username":"alice"}；步骤里用 {{username}} 引用' />
            </el-form-item>
            <el-form-item label="调试环境">
              <el-select v-model="debugEnvId" clearable placeholder="可选：试运行时作为 baseUrl" style="width: 100%">
                <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
              </el-select>
              <div class="agent-status">
                <el-tag size="small" :type="localAgentOnline ? 'success' : 'info'">
                  本地调试代理：{{ localAgentOnline ? '已连接' : '未连接' }}
                </el-tag>
                <span v-if="!localAgentOnline" class="hint">
                  启动 ui-runner 后可直接在你电脑上执行；未启动时使用平台内置浏览器
                </span>
              </div>
            </el-form-item>
            <el-form-item label="描述">
              <el-input v-model="form.description" placeholder="可选" />
            </el-form-item>
            <template v-if="form.executorType === 'CI'">
              <el-form-item label="CI Webhook">
                <el-input v-model="form.ciWebhook" placeholder="如 https://jenkins.example.com/job/pulse-ui/build?token=xxx" />
              </el-form-item>
              <el-form-item label="CI Token">
                <el-input v-model="form.ciToken" placeholder="可选，作为 Authorization: Bearer 发送" show-password />
              </el-form-item>
            </template>
          </el-form>
        </el-collapse-item>
      </el-collapse>

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="success" plain :loading="debugLoading" :disabled="steps.length === 0" @click="debugRun()">
          试运行全部
        </el-button>
        <el-button type="primary" :disabled="!form.name" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="debugVisible" title="试运行结果" width="920px" top="5vh">
      <el-alert v-if="debugResult" :type="debugResult.status === 'SUCCESS' ? 'success' : 'error'" :closable="false" show-icon
        :title="`${debugModeText}${debugResult.status === 'SUCCESS' ? '通过' : '失败'}`" :description="debugResult.message || ''" />
      <el-table :data="debugResult?.steps || []" size="small" border style="margin-top: 12px">
        <el-table-column prop="seq" label="#" width="45" />
        <el-table-column prop="action" label="动作" width="120" />
        <el-table-column prop="selector" label="选择器 / 路径" min-width="180" show-overflow-tooltip />
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'SUCCESS' ? 'success' : 'danger'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="durationMs" label="耗时(ms)" width="90" />
        <el-table-column prop="error" label="错误" min-width="160" show-overflow-tooltip />
        <el-table-column label="截图" width="110">
          <template #default="{ row }">
            <el-image v-if="row.screenshot" :src="row.screenshot" :preview-src-list="[row.screenshot]"
              fit="cover" style="width: 72px; height: 44px; border-radius: 4px; cursor: zoom-in" />
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="debugResult" class="debug-tip">
        <template v-if="debugResult.mode === 'LOCAL'">
          浏览器运行在你的本机调试代理上；以 <code>HEADLESS=false</code> 启动代理可直接看到操作窗口。
        </template>
        <template v-else-if="debugResult.mode === 'BROWSER'">
          截图来自平台内置无头浏览器；若后端配置 <code>pulse.debug-browser.headless=false</code>，可看到真实浏览器窗口。
        </template>
        <template v-else>
          未执行浏览器，仅检查步骤字段与变量；启用本地代理或内置调试浏览器后会返回真实截图。
        </template>
      </div>
    </el-dialog>

    <el-dialog v-model="triggerVisible" title="触发 UI 执行" width="480px">
      <el-form label-width="80px">
        <el-form-item label="环境">
          <el-select v-model="triggerEnvId" clearable placeholder="可选：作为 baseUrl 传给 Runner / CI" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
        <div v-if="lastRun" class="trigger-result">
          <el-tag :type="lastRun.status === 'SUCCESS' ? 'success' : lastRun.status === 'FAILED' ? 'danger' : 'warning'">
            {{ lastRun.status }}
          </el-tag>
          <div class="msg">{{ lastRun.message }}</div>
          <div v-if="lastRun.runnerId" class="msg">平台 Runner 模式：结果会自动轮询回写，可在「记录 → 详情」查看每步结果与截图</div>
          <div v-else class="msg">CI 回调：POST /api/ui-runs/{{ lastRun.id }}/callback</div>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="triggerVisible = false">关闭</el-button>
        <el-button type="primary" :loading="triggering" @click="doTrigger">触发</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="historyVisible" :title="`执行记录 - ${historyName}`" width="780px">
      <el-table :data="history" v-loading="historyLoading" size="small" stripe empty-text="暂无记录">
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="triggerType" label="触发方式" width="100" />
        <el-table-column prop="message" label="信息" min-width="300" show-overflow-tooltip />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="运行详情" width="900px">
      <el-descriptions :column="3" border>
        <el-descriptions-item label="状态">{{ detailRun?.status }}</el-descriptions-item>
        <el-descriptions-item label="触发方式">{{ detailRun?.triggerType }}</el-descriptions-item>
        <el-descriptions-item label="Runner">{{ detailRun?.runnerId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="信息" :span="3">{{ detailRun?.message || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="detailRun?.steps || []" size="small" border style="margin-top: 12px" empty-text="暂无步骤结果">
        <el-table-column prop="seq" label="#" width="55" />
        <el-table-column prop="action" label="动作" width="120" />
        <el-table-column prop="selector" label="选择器 / 路径" min-width="200" show-overflow-tooltip />
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'SUCCESS' ? 'success' : 'danger'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="durationMs" label="耗时(ms)" width="90" />
        <el-table-column prop="error" label="错误" min-width="180" show-overflow-tooltip />
      </el-table>
      <div v-if="detailRun?.artifacts?.length" class="artifacts">
        <div>附件：</div>
        <div v-for="(a, i) in detailRun.artifacts" :key="i">· {{ a.name }}（{{ a.path }}）</div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { EnvironmentItem, UiCase, UiDebugResult, UiRun, UiRunnerItem, UiStep } from '../types'

const list = ref<UiCase[]>([])
const environments = ref<EnvironmentItem[]>([])
const runners = ref<UiRunnerItem[]>([])
const loading = ref(false)
const visible = ref(false)
const steps = ref<UiStep[]>([])
const form = reactive({
  id: '', name: '', description: '', browser: 'chrome', ciWebhook: '', ciToken: '',
  executorType: 'CI', runnerId: undefined as string | undefined, variables: ''
})
const advancedOpen = ref<string[]>([])
const advancedSummary = computed(() => {
  const exec = form.executorType === 'RUNNER'
    ? (runners.value.find((r) => r.id === form.runnerId)?.name || '平台 Runner（自动）')
    : '外部 CI'
  let varCount = 0
  try {
    varCount = Object.keys(JSON.parse(form.variables || '{}')).length
  } catch {
    varCount = 0
  }
  return `执行：${exec} · ${form.browser} · 变量 ${varCount} 个`
})

const triggerVisible = ref(false)
const triggerCaseId = ref('')
const triggerEnvId = ref<string>()
const triggerRunnerId = ref<string>()
const triggering = ref(false)
const lastRun = ref<UiRun | null>(null)

const historyVisible = ref(false)
const historyName = ref('')
const history = ref<UiRun[]>([])
const historyLoading = ref(false)

const detailVisible = ref(false)
const detailRun = ref<UiRun | null>(null)

const debugEnvId = ref<string>()
const debugVisible = ref(false)
const debugLoading = ref(false)
const debugResult = ref<UiDebugResult | null>(null)
const LOCAL_AGENT_URL = 'http://127.0.0.1:9090'
const localAgentOnline = ref(false)
const debugModeText = computed(() =>
  (({ BROWSER: '内置浏览器', STATIC: '静态检查', RUNNER: 'Runner', LOCAL: '本地调试代理' }) as Record<string, string>)[debugResult.value?.mode || ''] || '试运行')
async function load() {
  loading.value = true
  try {
    list.value = await api.listUiCases()
    environments.value = await api.listEnvironments()
    runners.value = await api.listUiRunners()
    probeLocalAgent()
  } finally {
    loading.value = false
  }
}

async function probeLocalAgent() {
  try {
    const ctrl = new AbortController()
    const timer = setTimeout(() => ctrl.abort(), 1500)
    const res = await fetch(`${LOCAL_AGENT_URL}/api/info`, { signal: ctrl.signal })
    clearTimeout(timer)
    localAgentOnline.value = res.ok
  } catch {
    localAgentOnline.value = false
  }
}

function parseSteps(raw?: string): UiStep[] {
  if (!raw) return []
  try {
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

function openCreate() {
  const hasOnlineRunner = runners.value.some((r) => r.status === 'ONLINE')
  Object.assign(form, {
    id: '', name: '', description: '', browser: 'chrome', ciWebhook: '', ciToken: '',
    executorType: hasOnlineRunner ? 'RUNNER' : 'CI', runnerId: undefined, variables: ''
  })
  advancedOpen.value = []
  steps.value = [{ action: 'goto', selector: '/', timeout: 10000 }]
  visible.value = true
  probeLocalAgent()
}

function openEdit(row: UiCase) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    description: row.description || '',
    browser: row.browser || 'chrome',
    ciWebhook: row.ciWebhook || '',
    ciToken: '',
    executorType: row.executorType || 'CI',
    runnerId: row.runnerId,
    variables: row.variables || ''
  })
  steps.value = parseSteps(row.steps)
  advancedOpen.value = []
  visible.value = true
  probeLocalAgent()
}

function addStep() {
  steps.value.push({ action: 'click', selector: '', timeout: 5000 })
}

function moveStep(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= steps.value.length) return
  const [item] = steps.value.splice(index, 1)
  steps.value.splice(target, 0, item)
}

function duplicateStep(index: number) {
  steps.value.splice(index + 1, 0, { ...steps.value[index] })
}

async function clearSteps() {
  if (steps.value.length === 0) return
  await ElMessageBox.confirm('确认清空所有步骤？', '提示', { type: 'warning' })
  steps.value = []
}

const stepsJsonPreview = computed(() => JSON.stringify(steps.value, null, 2))

function selectorPlaceholder(row: UiStep) {
  switch (row.action) {
    case 'goto': return '/login 或 https://host/login'
    case 'fill':
    case 'select': return '输入框 / 下拉框选择器'
    case 'assertText': return '断言元素选择器'
    case 'assertVisible': return '需要可见的元素选择器'
    case 'upload': return 'file input 选择器'
    case 'wait':
    case 'js': return '可留空'
    default: return 'CSS / XPath / [data-testid=...]'
  }
}

function valuePlaceholder(row: UiStep) {
  switch (row.action) {
    case 'goto': return '可留空'
    case 'fill': return '要输入的内容，支持 {{变量}}'
    case 'select': return '选项值'
    case 'assertText': return '预期文本'
    case 'wait': return '毫秒，如 1000'
    case 'upload': return '文件绝对路径'
    case 'js': return 'JS 代码'
    default: return '可留空'
  }
}

function validateSteps(list: UiStep[] = steps.value): string | null {
  for (let i = 0; i < list.length; i++) {
    const s = list[i]
    const action = (s.action || '').toLowerCase()
    const selector = (s.selector || '').trim()
    const value = (s.value || '').trim()
    const n = i + 1
    if (action === 'goto' && !selector) return `第 ${n} 步：请填写页面路径`
    if (['click', 'fill', 'select', 'assertText', 'assertVisible', 'upload'].includes(action) && !selector) {
      return `第 ${n} 步：请填写选择器`
    }
    if (action === 'assertText' && !value) return `第 ${n} 步：请填写预期文本`
    if (action === 'upload' && !value) return `第 ${n} 步：请填写文件路径`
    if (action === 'js' && !value) return `第 ${n} 步：请填写 JS 代码`
  }
  return null
}

async function save() {
  const error = validateSteps()
  if (error) {
    ElMessage.warning(error)
    return
  }  const payload = {
    name: form.name,
    description: form.description || undefined,
    browser: form.browser,
    steps: JSON.stringify(steps.value),
    ciWebhook: form.executorType === 'CI' ? form.ciWebhook || undefined : undefined,
    ciToken: form.executorType === 'CI' ? form.ciToken || undefined : undefined,
    executorType: form.executorType,
    runnerId: form.executorType === 'RUNNER' ? form.runnerId : undefined,
    variables: form.variables || undefined
  }
  if (form.id) {
    await api.updateUiCase(form.id, payload)
  } else {
    await api.createUiCase(payload)
  }
  ElMessage.success('已保存')
  visible.value = false
  load()
}

async function remove(row: UiCase) {
  await ElMessageBox.confirm(`确认删除 UI 用例「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteUiCase(row.id)
  ElMessage.success('已删除')
  load()
}

function openTrigger(row: UiCase) {
  triggerCaseId.value = row.id
  triggerEnvId.value = environments.value[0]?.id
  triggerRunnerId.value = row.runnerId
  lastRun.value = null
  triggerVisible.value = true
}

async function doTrigger() {
  if (!lastRun.value) {
    triggering.value = true
    try {
      lastRun.value = await api.triggerUiCase(triggerCaseId.value, {
        environmentId: triggerEnvId.value,
        triggerType: 'MANUAL',
        runnerId: triggerRunnerId.value
      })
      ElMessage.success('已发起触发')
    } catch (e: any) {
      ElMessage.error(e.message || '触发失败')
    } finally {
      triggering.value = false
    }
  }
}

async function openHistory(row: UiCase) {
  historyName.value = row.name
  historyVisible.value = true
  historyLoading.value = true
  try {
    history.value = await api.listUiRuns(row.id)
  } finally {
    historyLoading.value = false
  }
}

function openDetail(run: UiRun) {
  detailRun.value = run
  detailVisible.value = true
}

async function debugRun(limit?: number) {
  const subset = limit ? steps.value.slice(0, limit) : steps.value
  if (subset.length === 0) {
    ElMessage.warning('没有可执行的步骤')
    return
  }
  const error = validateSteps(subset)
  if (error) {
    ElMessage.warning(error)
    return
  }
  const env = environments.value.find((e) => e.id === debugEnvId.value)
  debugLoading.value = true
  try {
    if (localAgentOnline.value) {
      const local = await runLocalDebug(subset, env?.baseUrl)
      if (local) {
        debugResult.value = local
        debugVisible.value = true
        return
      }
    }
    debugResult.value = await api.debugUiCase({
      browser: form.browser,
      steps: JSON.stringify(subset),
      variables: form.variables || undefined,
      baseUrl: env?.baseUrl,
      runnerId: form.runnerId
    })
    debugVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || '试运行失败')
  } finally {
    debugLoading.value = false
  }
}

/** 优先走本机调试代理：浏览器跑在用户电脑上，能直接看到窗口。 */
async function runLocalDebug(subset: UiStep[], baseUrl?: string): Promise<UiDebugResult | null> {
  try {
    const res = await fetch(`${LOCAL_AGENT_URL}/api/run`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        browser: form.browser,
        steps: JSON.stringify(subset),
        variables: form.variables || '{}',
        baseUrl: baseUrl || '',
        debug: true
      })
    })
    if (!res.ok) return null
    const started = await res.json()
    const deadline = Date.now() + 120000
    while (Date.now() < deadline) {
      await new Promise((r) => setTimeout(r, 400))
      const poll = await fetch(`${LOCAL_AGENT_URL}/api/run/${started.runId}`)
      if (!poll.ok) continue
      const data = await poll.json()
      if (data.status === 'SUCCESS' || data.status === 'FAILED') {
        return { mode: 'LOCAL', status: data.status, message: data.message, steps: data.steps || [] }
      }
    }
    return null
  } catch {
    localAgentOnline.value = false
    return null
  }
}

function runnerName(id?: string) {
  if (!id) return '自动选择'
  return runners.value.find((r) => r.id === id)?.name || 'Runner'
}

const statusType = (s: string): any =>
  (({ SUCCESS: 'success', FAILED: 'danger', RUNNING: 'primary', TRIGGERED: 'primary', PENDING: 'warning' }) as Record<string, any>)[s] || 'info'
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.steps-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 6px 0 10px;
  font-weight: 600;
}
.steps-sub {
  font-weight: 400;
  color: #909399;
  font-size: 12px;
  margin-left: 8px;
}
.adv-summary {
  margin-left: 12px;
  font-size: 12px;
  font-weight: 400;
  color: #909399;
}
.steps-json {
  margin: 0;
  font-size: 12px;
  color: #606266;
  background: #f8fafc;
  padding: 10px;
  border-radius: 6px;
  max-height: 220px;
  overflow: auto;
  white-space: pre-wrap;
}
.trigger-result {
  margin-top: 10px;
  line-height: 1.8;
}
.trigger-result .msg {
  font-size: 12px;
  color: #606266;
  word-break: break-all;
}
.artifacts {
  margin-top: 10px;
  font-size: 12px;
  color: #606266;
  line-height: 1.8;
}
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.debug-tip {
  margin-top: 10px;
  font-size: 12px;
  color: #909399;
}
.agent-status {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
  flex-wrap: wrap;
}
.muted {
  color: #c0c4cc;
}
</style>
