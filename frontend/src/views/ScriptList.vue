<template>
  <div>
    <div class="page-toolbar">
      <h3>脚本管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建脚本
      </el-button>
    </div>

    <el-table :data="scripts" v-loading="loading" stripe empty-text="暂无脚本，点击右上角新建">
      <el-table-column prop="name" label="脚本名" min-width="160" show-overflow-tooltip />
      <el-table-column prop="lang" label="语言" width="90" />
      <el-table-column label="版本" width="80">
        <template #default="{ row }">
          <el-tag size="small" type="info">v{{ row.currentVersion }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
      <el-table-column label="测试数据" min-width="180">
        <template #default="{ row }">
          <template v-if="row.testDataId">
            <el-tag size="small" type="success">{{ row.testDataName || '已绑定' }}</el-tag>
            <span style="margin-left: 6px; font-size: 12px; color: #909399">{{ strategyText(row.feederStrategy) }}</span>
          </template>
          <span v-else style="color: #c0c4cc">未绑定（按需绑定）</span>
        </template>
      </el-table-column>
      <el-table-column prop="contentLength" label="大小" width="90" />
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="success" @click="openBinding(row)">数据绑定</el-button>
          <el-button link type="info" @click="openVersions(row)">版本</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" title="新建脚本" width="720px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 demo_simulation" />
        </el-form-item>
        <el-form-item label="语言" required>
          <el-radio-group v-model="form.lang">
            <el-radio value="SCALA">Scala</el-radio>
            <el-radio value="JAVA">Java</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="模板">
          <el-select v-model="template" placeholder="从模板填充" clearable style="width: 100%"
            @change="applyTemplate">
            <el-option label="单接口 GET" value="get" />
            <el-option label="POST JSON 接口" value="post" />
            <el-option label="CSV 参数化 POST" value="csv" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="form.content" type="textarea" :rows="16"
            placeholder="Gatling Simulation 源码（Scala / Java DSL）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name || !form.content" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" :title="`编辑脚本（当前 v${editForm.currentVersion}）`" width="720px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="变更说明">
          <el-input v-model="editForm.changeNote" placeholder="本次改了什么（可选）" />
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="editForm.content" type="textarea" :rows="16"
            placeholder="Gatling Simulation 源码（Scala / Java DSL）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!editForm.content" @click="saveVersion">保存为新版本</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bindingVisible" :title="`数据绑定 - ${bindingForm.name}`" width="620px">
      <el-form label-width="90px">
        <el-form-item label="测试数据">
          <el-select v-model="bindingForm.testDataId" clearable placeholder="不绑定（脚本照常执行）" style="width: 100%">
            <el-option v-for="d in testDataOptions" :key="d.id" :label="`${d.name}（${d.dataType}）`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="bindingForm.testDataId" label="取数策略">
          <el-radio-group v-model="bindingForm.feederStrategy">
            <el-radio-button value="CIRCULAR">循环</el-radio-button>
            <el-radio-button value="RANDOM">随机</el-radio-button>
            <el-radio-button value="QUEUE">顺序（取完即止）</el-radio-button>
            <el-radio-button value="SHUFFLE">乱序</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="脚本参数">
          <template v-if="bindingParams.length">
            <el-tag v-for="p in bindingParams" :key="p" size="small" style="margin: 2px"
              :type="bindingMissing.includes(p) ? 'danger' : 'success'">
              {{ '${' + p + '}' }}
            </el-tag>
          </template>
          <span v-else style="color: #909399">脚本中未发现 {{ '${列名}' }} 形式的参数</span>
        </el-form-item>
      </el-form>
      <el-alert v-if="bindingMissing.length" type="warning" :closable="false" show-icon
        :title="`有 ${bindingMissing.length} 个参数在所选数据中找不到同名列`" :description="bindingMissing.join('、')" />
      <el-alert v-else-if="!bindingForm.testDataId && bindingParams.length" type="error" :closable="false" show-icon
        :title="`脚本引用了 ${bindingParams.length} 个参数但未绑定数据`"
        description="执行时这些 ${} 会因取不到值而报错，请绑定测试数据或去掉参数引用。" />
      <el-alert v-if="bindingForm.testDataId && !bindingHasFeed" type="warning" :closable="false" show-icon
        title="脚本中没有 feed(...)，绑定的数据不会被使用" style="margin-top: 8px" />
      <div style="margin-top: 12px; font-size: 12px; color: #909399; line-height: 1.6">
        脚本中用 <code>{{ '${列名}' }}</code> 引用，CSV 表头需与参数同名（如 <code>userId</code>）。<br />
        绑定后平台会把数据写入 injector 的 <code>data.csv</code>，并注入 <code>__FEEDER__</code>；未绑定则注入空 feeder（不取数）。
      </div>
      <template #footer>
        <el-button @click="bindingVisible = false">取消</el-button>
        <el-button type="primary" @click="saveBinding">保存绑定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="versionVisible" :title="`版本历史 - ${versionScriptName}`" width="640px">
      <el-table :data="versions" v-loading="versionLoading" stripe size="small" empty-text="暂无版本记录">
        <el-table-column label="版本" width="80">
          <template #default="{ row }">
            <el-tag size="small" type="info">v{{ row.version }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="changeNote" label="变更说明" min-width="180" show-overflow-tooltip />
        <el-table-column prop="contentLength" label="大小" width="90" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import type { ScriptItem, ScriptVersionItem, TestDataItem } from '../types'

const scripts = ref<ScriptItem[]>([])
const loading = ref(false)
const visible = ref(false)
const template = ref<string>()

const form = reactive({ name: '', description: '', lang: 'SCALA', content: '' })

const editVisible = ref(false)
const editForm = reactive({ id: '', name: '', currentVersion: 0, content: '', changeNote: '' })
const versionVisible = ref(false)
const versionScriptName = ref('')
const versions = ref<ScriptVersionItem[]>([])
const versionLoading = ref(false)

// 数据绑定
const bindingVisible = ref(false)
const bindingForm = reactive({ id: '', name: '', testDataId: undefined as string | undefined, feederStrategy: 'CIRCULAR' })
const bindingScriptContent = ref('')
const bindingHeaders = ref<string[]>([])
const testDataOptions = ref<TestDataItem[]>([])

const bindingParams = computed(() => {
  const found = new Set<string>()
  for (const m of bindingScriptContent.value.matchAll(/\$\{([A-Za-z_][A-Za-z0-9_]*)\}/g)) {
    found.add(m[1])
  }
  return Array.from(found)
})
const bindingMissing = computed(() =>
  bindingForm.testDataId ? bindingParams.value.filter((p) => !bindingHeaders.value.includes(p)) : []
)
const bindingHasFeed = computed(() => /\.feed\s*\(|\bfeed\s*\(/.test(bindingScriptContent.value))

const templates: Record<string, string> = {
  get: `import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._

class DemoSimulation extends Simulation {

  // baseUrl 由平台环境注入，脚本内不写真实地址
  val httpProtocol = http
    .baseUrl("__BASE_URL__")
    .acceptHeader("application/json")
    __PROTOCOL_CONFIG__

  // 平台按绑定注入：绑定时 = csv("data.csv").circular；未绑定 = 空 feeder（feed 为空操作）
  val feeder = __FEEDER__

  val scn = scenario("demo_scenario")
    .feed(feeder)
    .exec(http("GET /health").get("/health").check(status.is(200)))

  setUp(
    scn.inject(__INJECTION__).protocols(httpProtocol)
  )
}
`,
  post: `import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._

class DemoSimulation extends Simulation {

  val httpProtocol = http
    .baseUrl("__BASE_URL__")
    .acceptHeader("application/json")
    .contentTypeHeader("application/json")
    __PROTOCOL_CONFIG__

  val body = """{"key": "value"}"""

  // 平台按绑定注入：绑定时 = csv("data.csv").circular；未绑定 = 空 feeder
  val feeder = __FEEDER__

  val scn = scenario("demo_post")
    .feed(feeder)
    .exec(http("POST /api/submit")
      .post("/api/submit")
      .body(StringBody(body))
      .check(status.is(200)))

  setUp(
    scn.inject(__INJECTION__).protocols(httpProtocol)
  )
}
`,
  csv: `import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._

class CsvSimulation extends Simulation {

  val httpProtocol = http
    .baseUrl("__BASE_URL__")
    .acceptHeader("application/json")
    .contentTypeHeader("application/json")
    __PROTOCOL_CONFIG__

  // 绑定测试数据后由平台注入 csv("data.csv").<策略>；未绑定为空 feeder
  val feeder = __FEEDER__

  // 参数名与 CSV 表头一致，如表头 userId,skuId
  val scn = scenario("csv_demo")
    .feed(feeder)
    .exec(http("POST /api/order")
      .post("/api/order")
      .body(StringBody("""{"userId":"\${userId}","skuId":"\${skuId}"}"""))
      .check(status.is(200)))

  setUp(
    scn.inject(__INJECTION__).protocols(httpProtocol)
  )
}
`
}

function openCreate() {
  Object.assign(form, { name: '', description: '', lang: 'SCALA', content: '' })
  template.value = undefined
  visible.value = true
}

function applyTemplate(key: string) {
  if (key && templates[key]) form.content = templates[key]
}

async function openEdit(row: ScriptItem) {
  const detail = await api.getScript(row.id)
  Object.assign(editForm, {
    id: detail.id,
    name: detail.name,
    currentVersion: detail.currentVersion,
    content: detail.content,
    changeNote: ''
  })
  editVisible.value = true
}

async function saveVersion() {
  await api.createScriptVersion(editForm.id, { content: editForm.content, changeNote: editForm.changeNote })
  ElMessage.success('已保存为新版本')
  editVisible.value = false
  load()
}

async function openVersions(row: ScriptItem) {
  versionScriptName.value = row.name
  versionVisible.value = true
  versionLoading.value = true
  try {
    versions.value = await api.listScriptVersions(row.id)
  } finally {
    versionLoading.value = false
  }
}

async function openBinding(row: ScriptItem) {
  const detail = await api.getScript(row.id)
  bindingForm.id = detail.id
  bindingForm.name = detail.name
  bindingForm.testDataId = detail.testDataId
  bindingForm.feederStrategy = detail.feederStrategy || 'CIRCULAR'
  bindingScriptContent.value = detail.content
  bindingHeaders.value = []
  bindingVisible.value = true
  if (bindingForm.testDataId) {
    await loadBindingHeaders()
  }
}

async function loadBindingHeaders() {
  bindingHeaders.value = []
  if (!bindingForm.testDataId) {
    return
  }
  const d = await api.getTestData(bindingForm.testDataId)
  const firstLine = (d.content || '').split(/\r?\n/)[0] || ''
  const clean = firstLine.replace(/^\uFEFF/, '')
  bindingHeaders.value = clean ? parseCsvLine(clean) : []
}

function parseCsvLine(line: string): string[] {
  const out: string[] = []
  let cur = ''
  let quoted = false
  for (let i = 0; i < line.length; i++) {
    const c = line[i]
    if (quoted) {
      if (c === '"') {
        if (line[i + 1] === '"') {
          cur += '"'
          i++
        } else {
          quoted = false
        }
      } else {
        cur += c
      }
    } else if (c === '"') {
      quoted = true
    } else if (c === ',') {
      out.push(cur.trim())
      cur = ''
    } else {
      cur += c
    }
  }
  out.push(cur.trim())
  return out
}

async function saveBinding() {
  await api.bindScriptData(bindingForm.id, {
    testDataId: bindingForm.testDataId || undefined,
    feederStrategy: bindingForm.feederStrategy
  })
  ElMessage.success(bindingForm.testDataId ? '数据绑定已保存' : '已解绑测试数据')
  bindingVisible.value = false
  load()
}

watch(() => bindingForm.testDataId, loadBindingHeaders)

const strategyText = (s?: string) =>
  (({ CIRCULAR: '循环', RANDOM: '随机', QUEUE: '顺序', SHUFFLE: '乱序' }) as Record<string, string>)[s || 'CIRCULAR'] ||
  s ||
  '循环'

async function load() {
  loading.value = true
  try {
    scripts.value = await api.listScripts()
  } finally {
    loading.value = false
  }
}

async function loadTestData() {
  const all = await api.listTestData()
  testDataOptions.value = all.filter((d) => d.dataType === 'CSV' || d.dataType === 'JSON')
}

async function save() {
  await api.createScript({ ...form })
  ElMessage.success('脚本已保存')
  visible.value = false
  load()
}

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(() => {
  load()
  loadTestData()
})
</script>
