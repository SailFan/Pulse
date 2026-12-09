<template>
  <div>
    <div class="page-toolbar">
      <div>
        <h3 style="margin: 0">用例集合</h3>
        <div class="subtitle">接口测试 · 编排公共资源中的接口定义</div>
      </div>
      <div>
        <el-button @click="$router.push('/interfaces')">接口管理</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新建集合
        </el-button>
      </div>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无用例集合，点击右上角新建">
      <el-table-column prop="name" label="集合名" min-width="180" show-overflow-tooltip />
      <el-table-column prop="itemCount" label="接口数" width="90" />
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column label="更新时间" width="170">
        <template #default="{ row }">{{ fmt(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">编排</el-button>
          <el-button link type="success" @click="openRun(row)">运行</el-button>
          <el-button link type="info" @click="openHistory(row)">记录</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑集合' : '新建集合'" width="520px">
      <el-form label-width="80px">
        <el-form-item label="集合名" required>
          <el-input v-model="form.name" placeholder="如 订单主流程" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" :title="`编排 - ${detail?.name || ''}`" size="60%">
      <div class="drawer-toolbar">
        <el-button size="small" type="primary" @click="openAddItems">添加接口</el-button>
        <el-button size="small" type="success" @click="openRunFromDetail">运行集合</el-button>
      </div>
      <div class="vars-panel">
        <div class="vars-title">
          当前参数
          <span v-if="detail?.lastRunAt" class="muted">（上次运行 {{ fmt(detail.lastRunAt) }}）</span>
        </div>
        <div v-if="detail && Object.keys(detail.variables || {}).length" class="vars-tags">
          <el-tag v-for="(v, k) in detail.variables" :key="k" size="small" style="margin: 2px">
            {{ k }}: {{ v }}
          </el-tag>
        </div>
        <span v-else class="muted">暂无参数；运行集合后显示本次运行变量</span>
      </div>
      <el-table :data="detail?.items || []" stripe size="small" empty-text="集合内暂无接口">
        <el-table-column label="顺序" width="70">
          <template #default="{ row }">{{ row.seq + 1 }}</template>
        </el-table-column>
        <el-table-column label="方法" width="90">
          <template #default="{ row }">
            <el-tag :type="methodType(row.method)" size="small">{{ row.method }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="接口名" min-width="150" show-overflow-tooltip />
        <el-table-column prop="path" label="路径" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="danger" @click="removeItem(row)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <el-dialog v-model="addVisible" title="添加接口到集合" width="640px">
      <el-table :data="allApis" height="360" @selection-change="onApiSelection" stripe>
        <el-table-column type="selection" width="45" />
        <el-table-column label="方法" width="90">
          <template #default="{ row }">
            <el-tag :type="methodType(row.method)" size="small">{{ row.method }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="接口名" min-width="150" show-overflow-tooltip />
        <el-table-column prop="path" label="路径" min-width="200" show-overflow-tooltip />
      </el-table>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" :disabled="pickedIds.length === 0" @click="addItems">添加选中({{ pickedIds.length }})</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="runVisible" title="运行集合" width="520px">
      <el-form label-width="80px">
        <el-form-item label="环境">
          <el-select v-model="runEnvId" clearable placeholder="选择环境（提供 baseUrl）" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="runVisible = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="doRun">运行</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resultVisible" title="运行结果" width="860px">
      <div v-if="runResult" class="run-summary">
        <el-tag :type="runResult.status === 'SUCCESS' ? 'success' : 'danger'">
          {{ runResult.status === 'SUCCESS' ? '全部通过' : '存在失败' }}
        </el-tag>
        <span>共 {{ runResult.total }} · 通过 {{ runResult.passed }} · 失败 {{ runResult.failed }} · 耗时 {{ runResult.durationMs }}ms</span>
      </div>
      <div v-if="runResult && Object.keys(runResult.variables || {}).length" class="run-vars">
        <span class="vars-label">运行后参数：</span>
        <el-tag v-for="(v, k) in runResult.variables" :key="k" size="small" style="margin: 2px">
          {{ k }}: {{ v }}
        </el-tag>
      </div>
      <el-table :data="runResult?.results || []" size="small" stripe max-height="420">
        <el-table-column label="结果" width="80">
          <template #default="{ row }">
            <el-tag :type="row.passed ? 'success' : 'danger'" size="small">{{ row.passed ? '通过' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="接口" min-width="130" show-overflow-tooltip />
        <el-table-column label="方法" width="80">
          <template #default="{ row }">{{ row.method }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态码" width="80" />
        <el-table-column prop="durationMs" label="耗时(ms)" width="90" />
        <el-table-column label="提取变量" min-width="150">
          <template #default="{ row }">
            <el-tag v-for="(v, k) in row.extracted || {}" :key="k" size="small" type="success" style="margin: 1px">
              {{ k }}: {{ v }}
            </el-tag>
            <span v-if="!row.extracted || Object.keys(row.extracted).length === 0" class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="错误 / 响应" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.error || row.responseSnippet || '-' }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="historyVisible" :title="`运行记录 - ${historyName}`" width="760px">
      <el-table :data="history" v-loading="historyLoading" size="small" stripe empty-text="暂无记录">
        <el-table-column label="结果" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" size="small">
              {{ row.status === 'SUCCESS' ? '通过' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="total" label="总数" width="70" />
        <el-table-column prop="passed" label="通过" width="70" />
        <el-table-column prop="failed" label="失败" width="70" />
        <el-table-column prop="durationMs" label="耗时(ms)" width="100" />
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
import type {
  ApiCollection,
  ApiCollectionDetail,
  ApiCollectionItemRef,
  ApiDefinition,
  ApiRun,
  ApiRunSummary,
  EnvironmentItem
} from '../types'

const list = ref<ApiCollection[]>([])
const environments = ref<EnvironmentItem[]>([])
const allApis = ref<ApiDefinition[]>([])
const loading = ref(false)

const editVisible = ref(false)
const form = reactive({ id: '', name: '', description: '' })

const detailVisible = ref(false)
const detail = ref<ApiCollectionDetail | null>(null)

const addVisible = ref(false)
const pickedIds = ref<string[]>([])

const runVisible = ref(false)
const runEnvId = ref<string>()
const running = ref(false)
const resultVisible = ref(false)
const runResult = ref<ApiRun | null>(null)
const runCollectionId = ref('')

const historyVisible = ref(false)
const historyName = ref('')
const history = ref<ApiRunSummary[]>([])
const historyLoading = ref(false)

async function load() {
  loading.value = true
  try {
    list.value = await api.listApiCollections()
    environments.value = await api.listEnvironments()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: '', name: '', description: '' })
  editVisible.value = true
}

async function save() {
  if (form.id) {
    await api.updateApiCollection(form.id, { name: form.name, description: form.description || undefined })
  } else {
    await api.createApiCollection({ name: form.name, description: form.description || undefined })
  }
  ElMessage.success('已保存')
  editVisible.value = false
  load()
}

async function remove(row: ApiCollection) {
  await ElMessageBox.confirm(`确认删除集合「${row.name}」？运行记录会一并删除。`, '提示', { type: 'warning' })
  await api.deleteApiCollection(row.id)
  ElMessage.success('已删除')
  load()
}

async function openDetail(row: ApiCollection) {
  detail.value = await api.getApiCollection(row.id)
  detailVisible.value = true
}

async function openAddItems() {
  if (!detail.value) return
  allApis.value = await api.listApiDefs()
  pickedIds.value = []
  addVisible.value = true
}

function onApiSelection(rows: ApiDefinition[]) {
  pickedIds.value = rows.map((r) => r.id)
}

async function addItems() {
  if (!detail.value) return
  detail.value = await api.addApiCollectionItems(detail.value.id, pickedIds.value)
  addVisible.value = false
  ElMessage.success('已添加')
  load()
}

async function removeItem(row: ApiCollectionItemRef) {
  if (!detail.value) return
  await api.removeApiCollectionItem(detail.value.id, row.id)
  detail.value = await api.getApiCollection(detail.value.id)
  load()
}

function openRun(row: ApiCollection) {
  runCollectionId.value = row.id
  runEnvId.value = environments.value[0]?.id
  runVisible.value = true
}

function openRunFromDetail() {
  if (!detail.value) return
  runCollectionId.value = detail.value.id
  runEnvId.value = environments.value[0]?.id
  runVisible.value = true
}

async function doRun() {
  running.value = true
  try {
    runResult.value = await api.runApiCollection(runCollectionId.value, runEnvId.value)
    runVisible.value = false
    resultVisible.value = true
    if (detail.value && detail.value.id === runCollectionId.value) {
      detail.value = await api.getApiCollection(detail.value.id)
    }
  } catch (e: any) {
    ElMessage.error(e.message || '运行失败')
  } finally {
    running.value = false
  }
}

async function openHistory(row: ApiCollection) {
  historyName.value = row.name
  historyVisible.value = true
  historyLoading.value = true
  try {
    history.value = await api.listApiRuns(row.id)
  } finally {
    historyLoading.value = false
  }
}

const methodType = (m: string): any =>
  (({ GET: 'success', POST: 'primary', PUT: 'warning', PATCH: 'warning', DELETE: 'danger' }) as Record<string, any>)[m] || 'info'
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.drawer-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.subtitle {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.run-summary {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
  font-size: 13px;
}
.vars-panel {
  background: #f8fafc;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 8px 12px;
  margin-bottom: 12px;
  font-size: 12px;
}
.vars-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.vars-tags {
  line-height: 1.9;
}
.vars-label {
  color: #909399;
}
.run-vars {
  margin-bottom: 10px;
  font-size: 12px;
  line-height: 1.9;
}
.muted {
  color: #909399;
}
</style>
