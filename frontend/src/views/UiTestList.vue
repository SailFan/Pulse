<template>
  <div>
    <div class="page-toolbar">
      <h3>UI 测试</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建 UI 用例
      </el-button>
    </div>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px"
      title="UI 执行交给 CI：平台编排步骤并触发 Webhook，CI（Playwright / Selenium）执行后回调结果，适配持续集成与定时任务。" />

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无 UI 用例，点击右上角新建">
      <el-table-column prop="name" label="用例名" min-width="170" show-overflow-tooltip />
      <el-table-column prop="browser" label="浏览器" width="100" />
      <el-table-column prop="stepCount" label="步骤数" width="80" />
      <el-table-column label="CI 集成" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.ciEnabled ? 'success' : 'info'">{{ row.ciEnabled ? '已配置' : '未配置' }}</el-tag>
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

    <el-dialog v-model="visible" :title="form.id ? '编辑 UI 用例' : '新建 UI 用例'" width="900px" top="5vh">
      <el-form label-width="90px">
        <el-form-item label="用例名" required>
          <el-input v-model="form.name" placeholder="如 登录-下单主流程" />
        </el-form-item>
        <el-form-item label="浏览器">
          <el-radio-group v-model="form.browser">
            <el-radio-button value="chrome">Chrome</el-radio-button>
            <el-radio-button value="firefox">Firefox</el-radio-button>
            <el-radio-button value="webkit">WebKit</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="CI Webhook">
          <el-input v-model="form.ciWebhook" placeholder="如 https://jenkins.example.com/job/pulse-ui/build?token=xxx" />
        </el-form-item>
        <el-form-item label="CI Token">
          <el-input v-model="form.ciToken" placeholder="可选，作为 Authorization: Bearer 发送" show-password />
        </el-form-item>
      </el-form>

      <div class="steps-head">
        <span>步骤编排</span>
        <el-button size="small" @click="addStep">添加步骤</el-button>
      </div>
      <el-table :data="steps" size="small" border empty-text="暂无步骤">
        <el-table-column label="序号" width="60">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="动作" width="150">
          <template #default="{ row }">
            <el-select v-model="row.action" size="small" style="width: 100%">
              <el-option label="打开页面 goto" value="goto" />
              <el-option label="点击 click" value="click" />
              <el-option label="输入 input" value="input" />
              <el-option label="断言文本 assertText" value="assertText" />
              <el-option label="断言可见 assertVisible" value="assertVisible" />
              <el-option label="等待 wait" value="wait" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="选择器 / 路径" min-width="220">
          <template #default="{ row }">
            <el-input v-model="row.selector" size="small" placeholder="CSS / XPath / 相对路径" />
          </template>
        </el-table-column>
        <el-table-column label="值" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.value" size="small" placeholder="输入内容 / 预期文本 / 毫秒" />
          </template>
        </el-table-column>
        <el-table-column label="超时(ms)" width="110">
          <template #default="{ row }">
            <el-input-number v-model="row.timeout" size="small" :min="0" :step="500" controls-position="right" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="steps.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="triggerVisible" title="触发 UI 执行" width="480px">
      <el-form label-width="80px">
        <el-form-item label="环境">
          <el-select v-model="triggerEnvId" clearable placeholder="可选，作为 baseUrl 传给 CI" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
        <div v-if="lastRun" class="trigger-result">
          <el-tag :type="lastRun.status === 'SUCCESS' ? 'success' : lastRun.status === 'FAILED' ? 'danger' : 'warning'">
            {{ lastRun.status }}
          </el-tag>
          <div class="msg">{{ lastRun.message }}</div>
          <div class="msg">回调：POST /api/ui-runs/{{ lastRun.id }}/callback</div>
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
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { EnvironmentItem, UiCase, UiRun, UiStep } from '../types'

const list = ref<UiCase[]>([])
const environments = ref<EnvironmentItem[]>([])
const loading = ref(false)
const visible = ref(false)
const steps = ref<UiStep[]>([])
const form = reactive({
  id: '', name: '', description: '', browser: 'chrome', ciWebhook: '', ciToken: ''
})

const triggerVisible = ref(false)
const triggerCaseId = ref('')
const triggerEnvId = ref<string>()
const triggering = ref(false)
const lastRun = ref<UiRun | null>(null)

const historyVisible = ref(false)
const historyName = ref('')
const history = ref<UiRun[]>([])
const historyLoading = ref(false)

async function load() {
  loading.value = true
  try {
    list.value = await api.listUiCases()
    environments.value = await api.listEnvironments()
  } finally {
    loading.value = false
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
  Object.assign(form, { id: '', name: '', description: '', browser: 'chrome', ciWebhook: '', ciToken: '' })
  steps.value = [{ action: 'goto', selector: '/', timeout: 10000 }]
  visible.value = true
}

function openEdit(row: UiCase) {
  Object.assign(form, {
    id: row.id,
    name: row.name,
    description: row.description || '',
    browser: row.browser || 'chrome',
    ciWebhook: row.ciWebhook || '',
    ciToken: ''
  })
  steps.value = parseSteps(row.steps)
  visible.value = true
}

function addStep() {
  steps.value.push({ action: 'click', selector: '', timeout: 5000 })
}

async function save() {
  const payload = {
    name: form.name,
    description: form.description || undefined,
    browser: form.browser,
    steps: JSON.stringify(steps.value),
    ciWebhook: form.ciWebhook || undefined,
    ciToken: form.ciToken || undefined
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
  lastRun.value = null
  triggerVisible.value = true
}

async function doTrigger() {
  if (!lastRun.value) {
    triggering.value = true
    try {
      lastRun.value = await api.triggerUiCase(triggerCaseId.value, {
        environmentId: triggerEnvId.value,
        triggerType: 'MANUAL'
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

const statusType = (s: string): any =>
  (({ SUCCESS: 'success', FAILED: 'danger', TRIGGERED: 'primary', PENDING: 'warning' }) as Record<string, any>)[s] || 'info'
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
.trigger-result {
  margin-top: 10px;
  line-height: 1.8;
}
.trigger-result .msg {
  font-size: 12px;
  color: #606266;
  word-break: break-all;
}
</style>
