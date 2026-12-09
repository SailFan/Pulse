<template>
  <div>
    <div class="page-toolbar">
      <div>
        <h3 style="margin: 0">接口管理</h3>
        <div class="subtitle">公共资源 · 服务承载公共配置（baseUrl / 公共请求头），接口只留自己的定义</div>
      </div>
      <div>
        <el-button @click="$router.push('/collections')">用例集合</el-button>
        <el-button @click="openImport">导入</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新建接口
        </el-button>
      </div>
    </div>

    <div class="api-layout">
      <el-card class="side" body-style="padding: 8px">
        <div class="side-head">
          <span>服务 / 目录</span>
          <el-button link type="primary" @click="openServiceCreate">新建服务</el-button>
        </div>
        <div class="tree-node" :class="{ active: !filterServiceId && !filterUnclassified }" @click="clearFilter">
          <span class="name">全部接口</span>
          <span class="count">{{ defs.length }}</span>
        </div>
        <div class="tree-node" :class="{ active: filterUnclassified }" @click="selectUnclassified">
          <span class="name">未分类</span>
          <span class="count">{{ unclassifiedCount }}</span>
        </div>
        <div v-for="s in services" :key="s.id" class="service-block">
          <div class="tree-node service" :class="{ active: filterServiceId === s.id && !filterDirectoryId }"
            @click="selectService(s)">
            <span class="name">{{ s.name }}</span>
            <span class="count">{{ s.apiCount }}</span>
            <span class="ops">
              <el-button link size="small" @click.stop="openServiceEdit(s)">配置</el-button>
              <el-button link size="small" @click.stop="addDirectory(s)">+目录</el-button>
            </span>
          </div>
          <div v-for="d in directories[s.id] || []" :key="d.id" class="tree-node dir"
            :class="{ active: filterDirectoryId === d.id }" @click="selectDirectory(s, d)">
            <span class="name">{{ d.name }}</span>
            <span class="count">{{ d.apiCount }}</span>
            <el-button link size="small" class="del" @click.stop="removeDirectory(d)">×</el-button>
          </div>
        </div>
        <div v-if="services.length === 0" class="empty-hint">暂无服务，点击「新建服务」按系统归类接口</div>
      </el-card>

      <div class="content">
        <div class="filter-bar">
          <el-tag v-if="filterServiceId" closable @close="clearFilter">
            {{ serviceName(filterServiceId) }}<template v-if="filterDirectoryId"> / {{ directoryName(filterDirectoryId) }}</template>
          </el-tag>
          <span class="filter-count">共 {{ visibleDefs.length }} 个接口</span>
        </div>
        <el-table :data="visibleDefs" v-loading="loading" stripe empty-text="该分类下暂无接口">
          <el-table-column label="方法" width="90">
            <template #default="{ row }">
              <el-tag :type="methodType(row.method)" size="small">{{ row.method }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="接口名" min-width="150" show-overflow-tooltip />
          <el-table-column prop="path" label="路径" min-width="200" show-overflow-tooltip />
          <el-table-column label="服务 / 目录" min-width="150">
            <template #default="{ row }">
              <span v-if="row.serviceName">{{ row.serviceName }}</span>
              <span v-else class="muted">未分类</span>
              <span v-if="row.directoryName" class="muted"> / {{ row.directoryName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="更新时间" width="160">
            <template #default="{ row }">{{ fmt(row.updatedAt || row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="240" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="success" @click="quickDebug(row)">发送</el-button>
              <el-button link type="warning" @click="openPerf(row)">生成压测</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="serviceVisible" :title="serviceForm.id ? '服务配置' : '新建服务'" width="760px">
      <el-form label-width="90px">
        <el-form-item label="服务名" required>
          <el-input v-model="serviceForm.name" placeholder="如 订单服务" />
        </el-form-item>
        <el-form-item label="编码">
          <el-input v-model="serviceForm.code" placeholder="如 order-service" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="serviceForm.owner" placeholder="可选" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="serviceForm.description" placeholder="可选" />
        </el-form-item>
      </el-form>

      <el-divider content-position="left">公共配置（按环境）</el-divider>
      <div class="hint">baseUrl 与公共请求头挂在服务上，接口不再重复；接口可覆盖同名请求头。</div>
      <el-table :data="envRows" size="small" border style="margin-top: 10px">
        <el-table-column prop="environmentName" label="环境" width="130" />
        <el-table-column label="baseUrl" min-width="240">
          <template #default="{ row }">
            <el-input v-model="row.baseUrl" size="small" placeholder="留空则用环境全局 baseUrl" />
          </template>
        </el-table-column>
        <el-table-column label="公共请求头(JSON)" min-width="220">
          <template #default="{ row }">
            <el-input v-model="row.headers" size="small" placeholder='如 {"X-App":"pulse"}' />
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button v-if="serviceForm.id" type="danger" plain @click="removeService">删除服务</el-button>
        <el-button @click="serviceVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!serviceForm.name" @click="saveService">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="导入接口" width="720px">
      <el-upload drag :auto-upload="false" :show-file-list="false" accept=".json,.yaml,.yml"
        :on-change="onImportFile">
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或<em>点击选择</em></div>
        <template #tip>
          <div class="hint">支持 Postman Collection、OpenAPI 3、Swagger 2（JSON / YAML）</div>
        </template>
      </el-upload>

      <div v-if="importFileName" class="import-file">
        <span>{{ importFileName }}</span>
        <el-tag v-if="importFormat" size="small" type="success">{{ importFormat }}</el-tag>
      </div>

      <el-form label-width="90px" style="margin-top: 14px">
        <el-form-item label="目标服务">
          <el-select v-model="importServiceId" clearable placeholder="不选则按文件自动创建服务" style="width: 100%">
            <el-option v-for="s in services" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="环境">
          <el-select v-model="importEnvId" clearable placeholder="可选：把文件中的 servers/baseUrl 写入该环境" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
      </el-form>

      <div v-if="importResult" class="import-result">
        <el-alert :type="importResult.errors.length ? 'warning' : 'success'" :closable="false" show-icon
          :title="`${importResult.format} 导入完成：新增 ${importResult.imported} 个，跳过 ${importResult.skipped} 个重复，新建目录 ${importResult.directories} 个`" />
        <div class="hint">服务：{{ importResult.serviceName }}（共解析 {{ importResult.total }} 个接口）</div>
        <div v-if="importResult.errors.length" class="hint" style="color: #e6a23c">
          {{ importResult.errors.slice(0, 8).join('；') }}
        </div>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :disabled="!importContent" :loading="importing" @click="doImport">开始导入</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="perfVisible" title="生成性能场景" width="760px" top="6vh">
      <el-form label-width="110px">
        <el-form-item label="源接口">
          <el-tag>{{ perfApiName }}</el-tag>
        </el-form-item>
        <el-form-item label="执行环境" required>
          <el-select v-model="perfForm.environmentId" placeholder="选择性能执行环境" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="场景名称">
          <el-input v-model="perfForm.name" placeholder="留空自动命名为「性能-接口名」" />
        </el-form-item>
        <el-form-item label="p95 上限(ms)">
          <el-input-number v-model="perfForm.targetP95" :min="0" :step="10" placeholder="可选" />
        </el-form-item>
        <el-form-item label="错误率上限">
          <el-input-number v-model="perfForm.targetErrorRate" :min="0" :max="1" :step="0.01" :precision="3"
            placeholder="可选（0~1）" />
        </el-form-item>
        <el-form-item label="测试数据">
          <el-select v-model="perfForm.testDataId" clearable placeholder="可选：接口里有 {{变量}} 时需要绑定" style="width: 100%">
            <el-option v-for="d in testDataOptions" :key="d.id" :label="d.name" :value="d.id" />
          </el-select>
        </el-form-item>
      </el-form>

      <div v-if="perfResult" class="perf-result">
        <el-alert :type="perfResult.warnings.length ? 'warning' : 'success'" :closable="false" show-icon
          :title="perfResult.warnings.length ? '已生成，但有需要注意的地方' : '已生成 Gatling 脚本并创建性能场景'" />
        <div v-for="(w, i) in perfResult.warnings" :key="i" class="perf-warn">· {{ w }}</div>
        <div class="perf-meta">脚本类名：{{ perfResult.className }} ｜ 脚本 id：{{ perfResult.scriptId }}</div>
        <pre class="perf-script">{{ perfResult.script }}</pre>
      </div>

      <template #footer>
        <el-button @click="perfVisible = false">关闭</el-button>
        <el-button v-if="perfResult" type="primary" @click="goPerfPlan">查看性能场景</el-button>
        <el-button v-else type="primary" :disabled="!perfForm.environmentId" :loading="perfGenerating"
          @click="doGeneratePerf">生成</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="visible" :title="form.id ? '编辑接口' : '新建接口'" width="920px" top="6vh">
      <el-form label-width="80px">
        <el-form-item label="接口名" required>
          <el-input v-model="form.name" placeholder="如 创建订单" />
        </el-form-item>
        <el-form-item label="请求" required>
          <div class="req-line">
            <el-select v-model="form.method" style="width: 110px">
              <el-option v-for="m in methods" :key="m" :label="m" :value="m" />
            </el-select>
            <el-input v-model="form.path" placeholder="/api/orders 或 https://host/path" />
          </div>
        </el-form-item>
        <el-form-item label="分类">
          <div class="req-line">
            <el-select v-model="form.serviceId" clearable placeholder="所属服务（推荐）" style="width: 220px"
              @change="onServiceChange">
              <el-option v-for="s in services" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
            <el-select v-model="form.directoryId" clearable placeholder="目录（留空按路径自动归类）" style="flex: 1"
              :disabled="!form.serviceId">
              <el-option v-for="d in formDirectories" :key="d.id" :label="d.name" :value="d.id" />
            </el-select>
          </div>
        </el-form-item>
        <el-form-item label="环境">
          <el-select v-model="debugEnvId" clearable placeholder="选择环境后即可发送" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
          <div v-if="effectiveBaseUrl" class="hint">实际 baseUrl：{{ effectiveBaseUrl }}（服务配置优先于环境）</div>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
      </el-form>

      <el-tabs v-model="tab">
        <el-tab-pane label="Query 参数" name="query">
          <el-input v-model="form.queryParams" type="textarea" :rows="7"
            placeholder='JSON 对象，如 {"page": 1, "size": 20}；支持 {{变量}}' />
        </el-tab-pane>
        <el-tab-pane label="请求头" name="headers">
          <el-input v-model="form.headers" type="textarea" :rows="7"
            placeholder='JSON 对象，如 {"Authorization": "Bearer {{token}}"}' />
        </el-tab-pane>
        <el-tab-pane label="请求体" name="body">
          <el-input v-model="form.body" type="textarea" :rows="7"
            placeholder='如 {"skuId": "A-01", "qty": 2}；支持 {{变量}}' />
        </el-tab-pane>
        <el-tab-pane label="前置脚本" name="script">
          <el-input v-model="form.preRequestScript" type="textarea" :rows="9"
            placeholder="// 发送前执行&#10;pm.environment.set('token', 'abc123');" />
          <div class="script-hint">
            可用：<code>pm.environment.set/get/unset</code>、<code>postman.setEnvironmentVariable</code>；
            脚本写入的变量只在本次集合运行内有效。<br />
            路径 / Query / Headers / Body 中可用 <code v-text="'{{变量名}}'"></code> 引用环境变量。
          </div>
        </el-tab-pane>
        <el-tab-pane label="响应提取" name="extract">
          <div class="script-hint">
            从响应中提取变量，供集合内下一个接口用 <code v-text="'{{变量名}}'"></code> 引用。
            来源 JSON 支持 <code>data.token</code>、<code>items[0].id</code>；REGEX 取第一个捕获组；作用域 ENV 会写回环境。
          </div>
          <el-table :data="extractorRows" size="small" border style="margin-top: 8px">
            <el-table-column label="变量名" width="150">
              <template #default="{ row }">
                <el-input v-model="row.variable" size="small" placeholder="token" />
              </template>
            </el-table-column>
            <el-table-column label="来源" width="120">
              <template #default="{ row }">
                <el-select v-model="row.source" size="small" style="width: 100%">
                  <el-option label="JSON 路径" value="JSON" />
                  <el-option label="响应头" value="HEADER" />
                  <el-option label="状态码" value="STATUS" />
                  <el-option label="正则" value="REGEX" />
                  <el-option label="整个响应体" value="BODY" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="表达式" min-width="220">
              <template #default="{ row }">
                <el-input v-model="row.expression" size="small" placeholder="data.token / X-Token / 正则" />
              </template>
            </el-table-column>
            <el-table-column label="默认值" width="130">
              <template #default="{ row }">
                <el-input v-model="row.defaultValue" size="small" placeholder="可选" />
              </template>
            </el-table-column>
            <el-table-column label="作用域" width="120">
              <template #default="{ row }">
                <el-select v-model="row.scope" size="small" style="width: 100%">
                  <el-option label="本次运行" value="RUN" />
                  <el-option label="写回环境" value="ENV" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="70">
              <template #default="{ $index }">
                <el-button link type="danger" @click="extractorRows.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button size="small" style="margin-top: 8px" @click="addExtractor">+ 添加提取规则</el-button>
        </el-tab-pane>
      </el-tabs>

      <el-divider content-position="left">响应</el-divider>
      <div v-if="response" class="resp">
        <div class="resp-meta">
          <el-tag :type="response.passed ? 'success' : 'danger'" size="small">
            {{ response.status ?? 'ERR' }} · {{ response.durationMs }}ms
          </el-tag>
          <span v-if="response.error" class="err">{{ response.error }}</span>
        </div>
        <pre class="resp-body">{{ response.responseSnippet || '（空响应）' }}</pre>
        <div v-if="response.variables && Object.keys(response.variables).length" class="resp-vars">
          <span class="vars-label">当前变量：</span>
          <el-tag v-for="(v, k) in response.variables" :key="k" size="small" style="margin: 2px">
            {{ k }} = {{ v }}
          </el-tag>
        </div>
        <div v-if="response.extracted && Object.keys(response.extracted).length" class="resp-vars">
          <span class="vars-label">本次提取：</span>
          <el-tag v-for="(v, k) in response.extracted" :key="k" size="small" type="success" style="margin: 2px">
            {{ k }} = {{ v }}
          </el-tag>
        </div>
        <div v-if="response.warnings && response.warnings.length" class="resp-vars warn">
          {{ response.warnings.join('；') }}
        </div>
      </div>
      <div v-else class="hint">点击「发送」用所选环境发一次真实请求（需先保存接口）。</div>

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button :loading="debugging" @click="debug">发送</el-button>
        <el-button type="primary" :disabled="!form.name || !form.path" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type {
  ApiCallResult,
  ApiDefinition,
  ApiDirectoryItem,
  ApiImportResult,
  ApiServiceEnvItem,
  ApiServiceItem,
  EnvironmentItem,
  PerfGenerateResult,
  TestDataItem
} from '../types'

const router = useRouter()

const defs = ref<ApiDefinition[]>([])
const services = ref<ApiServiceItem[]>([])
const directories = reactive<Record<string, ApiDirectoryItem[]>>({})
const environments = ref<EnvironmentItem[]>([])
const loading = ref(false)

const filterServiceId = ref<string | null>(null)
const filterDirectoryId = ref<string | null>(null)
const filterUnclassified = ref(false)

const visible = ref(false)
const tab = ref('query')
const debugEnvId = ref<string>()
const response = ref<ApiCallResult | null>(null)
const debugging = ref(false)
const methods = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD', 'OPTIONS']

const form = reactive({
  id: '',
  name: '',
  method: 'GET',
  path: '',
  serviceId: undefined as string | undefined,
  directoryId: undefined as string | undefined,
  description: '',
  headers: '',
  queryParams: '',
  body: '',
  preRequestScript: ''
})
const extractorRows = ref<{ variable: string; source: string; expression: string; defaultValue: string; scope: string }[]>([])
const formDirectories = ref<ApiDirectoryItem[]>([])
const formServiceEnvs = ref<ApiServiceEnvItem[]>([])

const serviceVisible = ref(false)
const serviceForm = reactive({ id: '', name: '', code: '', owner: '', description: '' })
const envRows = ref<{ environmentId: string; environmentName: string; baseUrl: string; headers: string }[]>([])

const importVisible = ref(false)
const importing = ref(false)
const importContent = ref('')
const importFileName = ref('')
const importFormat = ref('')
const importServiceId = ref<string>()
const importEnvId = ref<string>()
const importResult = ref<ApiImportResult | null>(null)

const perfVisible = ref(false)
const perfApiId = ref('')
const perfApiName = ref('')
const perfGenerating = ref(false)
const perfResult = ref<PerfGenerateResult | null>(null)
const testDataOptions = ref<TestDataItem[]>([])
const perfForm = reactive({
  environmentId: undefined as string | undefined,
  name: '',
  targetP95: undefined as number | undefined,
  targetErrorRate: undefined as number | undefined,
  testDataId: undefined as string | undefined
})

const unclassifiedCount = computed(() => defs.value.filter((d) => !d.serviceId).length)
const visibleDefs = computed(() => {
  if (filterUnclassified.value) return defs.value.filter((d) => !d.serviceId)
  if (filterDirectoryId.value) return defs.value.filter((d) => d.directoryId === filterDirectoryId.value)
  if (filterServiceId.value) return defs.value.filter((d) => d.serviceId === filterServiceId.value)
  return defs.value
})
const effectiveBaseUrl = computed(() => {
  if (!debugEnvId.value) return ''
  const env = environments.value.find((e) => e.id === debugEnvId.value)
  if (form.serviceId) {
    const se = formServiceEnvs.value.find((s) => s.environmentId === debugEnvId.value)
    if (se?.baseUrl) return se.baseUrl
  }
  return env?.baseUrl || ''
})

function serviceName(id: string | null) {
  return services.value.find((s) => s.id === id)?.name || ''
}
function directoryName(id: string | null) {
  for (const list of Object.values(directories)) {
    const d = list.find((x) => x.id === id)
    if (d) return d.name
  }
  return ''
}

function clearFilter() {
  filterServiceId.value = null
  filterDirectoryId.value = null
  filterUnclassified.value = false
}
function selectUnclassified() {
  filterServiceId.value = null
  filterDirectoryId.value = null
  filterUnclassified.value = true
}
function selectService(s: ApiServiceItem) {
  filterServiceId.value = s.id
  filterDirectoryId.value = null
  filterUnclassified.value = false
}
function selectDirectory(s: ApiServiceItem, d: ApiDirectoryItem) {
  filterServiceId.value = s.id
  filterDirectoryId.value = d.id
  filterUnclassified.value = false
}

async function load() {
  loading.value = true
  try {
    defs.value = await api.listApiDefs()
    services.value = await api.listApiServices()
    environments.value = await api.listEnvironments()
    for (const s of services.value) {
      directories[s.id] = await api.listApiDirectories(s.id)
    }
  } finally {
    loading.value = false
  }
}

async function loadDirectories(serviceId: string) {
  directories[serviceId] = await api.listApiDirectories(serviceId)
}

// ---------------- 服务 ----------------
function openServiceCreate() {
  Object.assign(serviceForm, { id: '', name: '', code: '', owner: '', description: '' })
  envRows.value = environments.value.map((e) => ({
    environmentId: e.id,
    environmentName: e.name,
    baseUrl: '',
    headers: ''
  }))
  serviceVisible.value = true
}

async function openServiceEdit(s: ApiServiceItem) {
  Object.assign(serviceForm, {
    id: s.id, name: s.name, code: s.code || '', owner: s.owner || '', description: s.description || ''
  })
  const configs = await api.listApiServiceEnvs(s.id)
  envRows.value = environments.value.map((e) => {
    const cfg = configs.find((c) => c.environmentId === e.id)
    return {
      environmentId: e.id,
      environmentName: e.name,
      baseUrl: cfg?.baseUrl || '',
      headers: cfg?.headers || ''
    }
  })
  serviceVisible.value = true
}

async function saveService() {
  const payload = {
    name: serviceForm.name,
    code: serviceForm.code || undefined,
    owner: serviceForm.owner || undefined,
    description: serviceForm.description || undefined
  }
  if (serviceForm.id) {
    await api.updateApiService(serviceForm.id, payload)
  } else {
    const created = await api.createApiService(payload)
    serviceForm.id = created.id
  }
  for (const row of envRows.value) {
    if (row.baseUrl || row.headers) {
      await api.upsertApiServiceEnv(serviceForm.id, {
        environmentId: row.environmentId,
        baseUrl: row.baseUrl || undefined,
        headers: row.headers || undefined
      })
    }
  }
  ElMessage.success('服务已保存')
  serviceVisible.value = false
  load()
}

async function removeService() {
  await ElMessageBox.confirm(`确认删除服务「${serviceForm.name}」？`, '提示', { type: 'warning' })
  try {
    await api.deleteApiService(serviceForm.id)
    ElMessage.success('已删除')
    serviceVisible.value = false
    clearFilter()
    load()
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '删除失败')
  }
}

async function addDirectory(s: ApiServiceItem) {
  try {
    const { value } = await ElMessageBox.prompt('目录名', `在「${s.name}」下新建目录`, {
      inputPlaceholder: '如 order'
    })
    if (!value) return
    await api.createApiDirectory(s.id, value.trim())
    await loadDirectories(s.id)
    ElMessage.success('目录已创建')
  } catch {
    // 取消
  }
}

async function removeDirectory(d: ApiDirectoryItem) {
  await ElMessageBox.confirm(`确认删除目录「${d.name}」？目录下接口会回到服务根。`, '提示', { type: 'warning' })
  await api.deleteApiDirectory(d.id)
  await loadDirectories(d.serviceId)
  load()
}

// ---------------- 导入 ----------------
function openImport() {
  importVisible.value = true
  importContent.value = ''
  importFileName.value = ''
  importFormat.value = ''
  importServiceId.value = undefined
  importEnvId.value = undefined
  importResult.value = null
}

function guessFormat(text: string) {
  const head = text.slice(0, 20000)
  if (/"openapi"\s*:/.test(head) || /^\s*openapi\s*:/m.test(head)) return 'OpenAPI 3'
  if (/"swagger"\s*:/.test(head) || /^\s*swagger\s*:/m.test(head)) return 'Swagger 2'
  if (/"item"\s*:/.test(head) && /"info"\s*:/.test(head)) return 'Postman Collection'
  return ''
}

function onImportFile(file: any) {
  const raw: File = file.raw
  if (!raw) return
  const reader = new FileReader()
  reader.onload = () => {
    importContent.value = String(reader.result || '')
    importFileName.value = raw.name
    importFormat.value = guessFormat(importContent.value)
    importResult.value = null
  }
  reader.readAsText(raw, 'utf-8')
}

async function doImport() {
  importing.value = true
  try {
    importResult.value = await api.importApis({
      fileName: importFileName.value || undefined,
      content: importContent.value,
      serviceId: importServiceId.value || undefined,
      environmentId: importEnvId.value || undefined
    })
    ElMessage.success('导入完成')
    await load()
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '导入失败')
  } finally {
    importing.value = false
  }
}

// ---------------- 接口 ----------------
function reset() {
  Object.assign(form, {
    id: '', name: '', method: 'GET', path: '',
    serviceId: undefined, directoryId: undefined,
    description: '', headers: '', queryParams: '', body: '', preRequestScript: ''
  })
  response.value = null
  tab.value = 'query'
  extractorRows.value = []
  formDirectories.value = []
  formServiceEnvs.value = []
}

function addExtractor() {
  extractorRows.value.push({ variable: '', source: 'JSON', expression: '', defaultValue: '', scope: 'RUN' })
}

function parseExtractors(raw?: string) {
  if (!raw) return []
  try {
    const arr = JSON.parse(raw)
    if (!Array.isArray(arr)) return []
    return arr.map((x: any) => ({
      variable: x.variable || '',
      source: x.source || 'JSON',
      expression: x.expression || '',
      defaultValue: x.defaultValue || '',
      scope: x.scope || 'RUN'
    }))
  } catch {
    return []
  }
}

function openCreate() {
  reset()
  if (filterServiceId.value) {
    form.serviceId = filterServiceId.value
    form.directoryId = filterDirectoryId.value || undefined
    onServiceChange(form.serviceId)
  }
  visible.value = true
}

function openEdit(row: ApiDefinition) {
  reset()
  Object.assign(form, {
    id: row.id,
    name: row.name,
    method: row.method,
    path: row.path,
    serviceId: row.serviceId,
    directoryId: row.directoryId,
    description: row.description || '',
    headers: pretty(row.headers),
    queryParams: pretty(row.queryParams),
    body: row.body || '',
    preRequestScript: row.preRequestScript || ''
  })
  extractorRows.value = parseExtractors(row.responseExtractors)
  if (row.serviceId) onServiceChange(row.serviceId, true)
  visible.value = true
}

async function onServiceChange(serviceId?: string, keepDirectory = false) {
  if (!keepDirectory) {
    form.directoryId = undefined
  }
  formDirectories.value = []
  formServiceEnvs.value = []
  if (!serviceId) return
  formDirectories.value = await api.listApiDirectories(serviceId)
  formServiceEnvs.value = await api.listApiServiceEnvs(serviceId)
}

function pretty(v?: string) {
  if (!v) return ''
  try {
    return JSON.stringify(JSON.parse(v), null, 2)
  } catch {
    return v
  }
}

function payload() {
  return {
    name: form.name,
    method: form.method,
    path: form.path,
    serviceId: form.serviceId || undefined,
    directoryId: form.directoryId || undefined,
    description: form.description || undefined,
    headers: form.headers || undefined,
    queryParams: form.queryParams || undefined,
    body: form.body || undefined,
    preRequestScript: form.preRequestScript || undefined,
    responseExtractors: extractorRows.value.filter((r) => r.variable.trim()).length
      ? JSON.stringify(extractorRows.value.filter((r) => r.variable.trim()))
      : undefined
  }
}

async function save() {
  const saved = form.id ? await api.updateApiDef(form.id, payload()) : await api.createApiDef(payload())
  form.id = saved.id
  ElMessage.success('已保存')
  visible.value = false
  load()
}

async function debug() {
  if (!form.id) {
    ElMessage.warning('请先保存接口')
    return
  }
  debugging.value = true
  try {
    response.value = await api.debugApiDef(form.id, debugEnvId.value)
  } catch (e: any) {
    ElMessage.error(e.message || '发送失败')
  } finally {
    debugging.value = false
  }
}

async function quickDebug(row: ApiDefinition) {
  openEdit(row)
  response.value = null
  debugging.value = true
  try {
    response.value = await api.debugApiDef(row.id, debugEnvId.value)
  } catch (e: any) {
    ElMessage.error(e.message || '发送失败')
  } finally {
    debugging.value = false
  }
}

async function openPerf(row: ApiDefinition) {
  perfApiId.value = row.id
  perfApiName.value = row.name
  perfResult.value = null
  Object.assign(perfForm, {
    environmentId: environments.value[0]?.id,
    name: '',
    targetP95: undefined,
    targetErrorRate: undefined,
    testDataId: undefined
  })
  if (testDataOptions.value.length === 0) {
    testDataOptions.value = await api.listTestData()
  }
  perfVisible.value = true
}

async function doGeneratePerf() {
  perfGenerating.value = true
  try {
    perfResult.value = await api.generatePerfScenario(perfApiId.value, {
      name: perfForm.name || undefined,
      environmentId: perfForm.environmentId as string,
      targetP95: perfForm.targetP95,
      targetErrorRate: perfForm.targetErrorRate,
      testDataId: perfForm.testDataId
    })
    ElMessage.success('已生成脚本并创建性能场景')
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '生成失败')
  } finally {
    perfGenerating.value = false
  }
}

function goPerfPlan() {
  if (!perfResult.value) return
  const planId = perfResult.value.planId
  perfVisible.value = false
  router.push(`/plans/${planId}`)
}

async function remove(row: ApiDefinition) {
  await ElMessageBox.confirm(`确认删除接口「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteApiDef(row.id)
  ElMessage.success('已删除')
  load()
}

const methodType = (m: string): any =>
  (({ GET: 'success', POST: 'primary', PUT: 'warning', PATCH: 'warning', DELETE: 'danger' }) as Record<string, any>)[m] || 'info'
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.api-layout {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}
.side {
  width: 280px;
  flex: 0 0 280px;
}
.side-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  padding: 4px 6px 8px;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 6px;
}
.content {
  flex: 1;
  min-width: 0;
}
.tree-node {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 8px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
}
.tree-node:hover {
  background: #f5f7fa;
}
.tree-node.active {
  background: #ecf5ff;
  color: #409eff;
}
.tree-node.dir {
  padding-left: 26px;
}
.tree-node .name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tree-node .count {
  color: #909399;
  font-size: 12px;
}
.tree-node .ops {
  display: none;
}
.tree-node.service:hover .ops {
  display: inline-flex;
}
.tree-node .del {
  visibility: hidden;
}
.tree-node.dir:hover .del {
  visibility: visible;
}
.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.filter-count {
  color: #909399;
  font-size: 12px;
}
.subtitle {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.muted {
  color: #c0c4cc;
}
.req-line {
  display: flex;
  gap: 8px;
  width: 100%;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
.empty-hint {
  color: #c0c4cc;
  font-size: 12px;
  padding: 10px 8px;
  line-height: 1.7;
}
.script-hint {
  margin-top: 8px;
  font-size: 12px;
  color: #909399;
  line-height: 1.8;
}
.resp-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.resp-body {
  background: #0f172a;
  color: #e2e8f0;
  padding: 12px;
  border-radius: 6px;
  max-height: 260px;
  overflow: auto;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
.resp-vars {
  margin-top: 8px;
  font-size: 12px;
}
.vars-label {
  color: #909399;
}
.warn {
  color: #e6a23c;
}
.import-file {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
  font-size: 13px;
  color: #606266;
}
.import-result {
  margin-top: 14px;
  line-height: 1.9;
}
.perf-result {
  margin-top: 12px;
}
.perf-warn {
  color: #e6a23c;
  font-size: 12px;
  margin-top: 4px;
}
.perf-meta {
  color: #909399;
  font-size: 12px;
  margin: 8px 0;
}
.perf-script {
  background: #0f172a;
  color: #e2e8f0;
  padding: 12px;
  border-radius: 6px;
  max-height: 300px;
  overflow: auto;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
