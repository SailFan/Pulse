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
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="contentLength" label="大小" width="90" />
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import type { ScriptItem, ScriptVersionItem } from '../types'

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

  val scn = scenario("demo_scenario")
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

  val scn = scenario("demo_post")
    .exec(http("POST /api/submit")
      .post("/api/submit")
      .body(StringBody(body))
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

async function load() {
  loading.value = true
  try {
    scripts.value = await api.listScripts()
  } finally {
    loading.value = false
  }
}

async function save() {
  await api.createScript({ ...form })
  ElMessage.success('脚本已保存')
  visible.value = false
  load()
}

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>
