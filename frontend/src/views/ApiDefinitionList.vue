<template>
  <div>
    <div class="page-toolbar">
      <h3>接口管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建接口
      </el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无接口，点击右上角新建">
      <el-table-column label="方法" width="90">
        <template #default="{ row }">
          <el-tag :type="methodType(row.method)" size="small">{{ row.method }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="name" label="接口名" min-width="160" show-overflow-tooltip />
      <el-table-column prop="path" label="路径" min-width="220" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
      <el-table-column label="更新时间" width="170">
        <template #default="{ row }">{{ fmt(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="success" @click="quickDebug(row)">发送</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="form.id ? '编辑接口' : '新建接口'" width="920px" top="6vh">
      <el-form label-width="70px">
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
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="环境">
          <el-select v-model="debugEnvId" clearable placeholder="选择环境后即可发送（baseUrl 来自环境）" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
      </el-form>

      <el-tabs v-model="tab">
        <el-tab-pane label="Query 参数" name="query">
          <el-input v-model="form.queryParams" type="textarea" :rows="8"
            placeholder='JSON 对象，如 {"page": 1, "size": 20}' />
        </el-tab-pane>
        <el-tab-pane label="请求头" name="headers">
          <el-input v-model="form.headers" type="textarea" :rows="8"
            placeholder='JSON 对象，如 {"Authorization": "Bearer xxx"}' />
        </el-tab-pane>
        <el-tab-pane label="请求体" name="body">
          <el-input v-model="form.body" type="textarea" :rows="8"
            placeholder='如 {"skuId": "A-01", "qty": 2}' />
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
      </div>
      <div v-else class="hint">点击「发送」用所选环境发一次真实请求（需先保存接口）。</div>

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button :loading="debugging" @click="debug(false)">发送</el-button>
        <el-button type="primary" :disabled="!form.name || !form.path" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { ApiCallResult, ApiDefinition, EnvironmentItem } from '../types'

const list = ref<ApiDefinition[]>([])
const environments = ref<EnvironmentItem[]>([])
const loading = ref(false)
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
  description: '',
  headers: '',
  queryParams: '',
  body: ''
})

function reset() {
  Object.assign(form, {
    id: '', name: '', method: 'GET', path: '', description: '',
    headers: '', queryParams: '', body: ''
  })
  response.value = null
  tab.value = 'query'
}

function openCreate() {
  reset()
  visible.value = true
}

function openEdit(row: ApiDefinition) {
  reset()
  Object.assign(form, {
    id: row.id,
    name: row.name,
    method: row.method,
    path: row.path,
    description: row.description || '',
    headers: pretty(row.headers),
    queryParams: pretty(row.queryParams),
    body: row.body || ''
  })
  visible.value = true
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
    description: form.description || undefined,
    headers: form.headers || undefined,
    queryParams: form.queryParams || undefined,
    body: form.body || undefined
  }
}

async function save() {
  if (form.id) {
    await api.updateApiDef(form.id, payload())
  } else {
    const created = await api.createApiDef(payload())
    form.id = created.id
  }
  ElMessage.success('已保存')
  visible.value = false
  load()
}

async function debug(closeAfter = false) {
  if (!form.id) {
    ElMessage.warning('请先保存接口')
    return
  }
  debugging.value = true
  try {
    response.value = await api.debugApiDef(form.id, debugEnvId.value)
    if (closeAfter) return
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

async function remove(row: ApiDefinition) {
  await ElMessageBox.confirm(`确认删除接口「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteApiDef(row.id)
  ElMessage.success('已删除')
  load()
}

async function load() {
  loading.value = true
  try {
    list.value = await api.listApiDefs()
    environments.value = await api.listEnvironments()
  } finally {
    loading.value = false
  }
}

const methodType = (m: string): any =>
  (({ GET: 'success', POST: 'primary', PUT: 'warning', PATCH: 'warning', DELETE: 'danger' }) as Record<string, any>)[m] || 'info'
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.req-line {
  display: flex;
  gap: 8px;
  width: 100%;
}
.hint {
  color: #909399;
  font-size: 12px;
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
.err {
  color: #f56c6c;
  font-size: 12px;
}
</style>
