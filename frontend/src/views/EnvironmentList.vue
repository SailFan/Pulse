<template>
  <div>
    <div class="page-toolbar">
      <h3>环境管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建环境
      </el-button>
    </div>

    <el-table :data="environments" v-loading="loading" stripe empty-text="暂无环境，点击右上角新建">
      <el-table-column prop="name" label="名称" min-width="150" show-overflow-tooltip />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="typeTag(row.type)">{{ row.type }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="baseUrl" label="baseUrl" min-width="230" show-overflow-tooltip />
      <el-table-column label="环境变量" width="110">
        <template #default="{ row }">
          <el-tag v-if="varCount(row.variables) > 0" size="small" type="success">{{ varCount(row.variables) }} 个</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="超时(连接/读 ms)" width="150">
        <template #default="{ row }">
          {{ row.connectTimeoutMs || '-' }} / {{ row.readTimeoutMs || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="editing ? '编辑环境' : '新建环境'" width="600px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 性能测试环境" />
        </el-form-item>
        <el-form-item label="类型" required>
          <el-select v-model="form.type" style="width: 100%">
            <el-option label="TEST" value="TEST" />
            <el-option label="STAGING" value="STAGING" />
            <el-option label="PERF" value="PERF" />
            <el-option label="PROD" value="PROD" />
          </el-select>
        </el-form-item>
        <el-form-item label="baseUrl" required>
          <el-input v-model="form.baseUrl" placeholder="http://localhost:3000" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="headers">
          <el-input v-model="form.headers" type="textarea" :rows="2"
            placeholder='JSON，如 {"Authorization":"Bearer xxx"}' />
        </el-form-item>
        <el-form-item label="环境变量">
          <el-input v-model="form.variables" type="textarea" :rows="3"
            placeholder='JSON，如 {"token":"abc","userId":1001}' />
          <div class="hint">请求中用 <code v-text="'{{变量名}}'"></code> 引用；前置脚本可用 <code>pm.environment.set('token', 'xxx')</code> 写入，写入后自动保存到环境。</div>
        </el-form-item>
        <el-form-item label="连接超时(ms)">
          <el-input-number v-model="form.connectTimeoutMs" :min="0" :step="100" placeholder="可选" />
        </el-form-item>
        <el-form-item label="读超时(ms)">
          <el-input-number v-model="form.readTimeoutMs" :min="0" :step="100" placeholder="可选" />
        </el-form-item>
        <el-form-item label="凭证">
          <el-select v-model="form.credentialId" placeholder="关联凭证（注入认证头，可选）" clearable style="width: 100%">
            <el-option v-for="c in credentials" :key="c.id" :label="`${c.name} (${c.credentialType})`" :value="c.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name || !form.type || !form.baseUrl" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { CredentialItem, EnvironmentItem } from '../types'

const environments = ref<EnvironmentItem[]>([])
const credentials = ref<CredentialItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)

const form = reactive({
  name: '',
  type: 'TEST',
  baseUrl: '',
  description: '',
  headers: '',
  variables: '',
  connectTimeoutMs: undefined as number | undefined,
  readTimeoutMs: undefined as number | undefined,
  credentialId: undefined as string | undefined
})

const typeTag = (t: string): any =>
  (({ TEST: 'info', STAGING: 'warning', PERF: 'primary', PROD: 'danger' }) as Record<string, any>)[t] || 'info'

function varCount(v?: string): number {
  if (!v) return 0
  try {
    const obj = JSON.parse(v)
    return obj && typeof obj === 'object' ? Object.keys(obj).length : 0
  } catch {
    return 0
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, {
    name: '',
    type: 'TEST',
    baseUrl: '',
    description: '',
    headers: '',
    variables: '',
    connectTimeoutMs: undefined,
    readTimeoutMs: undefined,
    credentialId: undefined
  })
  visible.value = true
}

function openEdit(row: EnvironmentItem) {
  editing.value = row.id
  Object.assign(form, {
    name: row.name,
    type: row.type,
    baseUrl: row.baseUrl,
    description: row.description || '',
    headers: row.headers || '',
    variables: row.variables || '',
    connectTimeoutMs: row.connectTimeoutMs,
    readTimeoutMs: row.readTimeoutMs,
    credentialId: row.credentialId
  })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    environments.value = await api.listEnvironments()
    credentials.value = await api.listCredentials()
  } finally {
    loading.value = false
  }
}

async function save() {
  const payload = {
    name: form.name,
    type: form.type,
    baseUrl: form.baseUrl,
    description: form.description || undefined,
    headers: form.headers || undefined,
    variables: form.variables || undefined,
    connectTimeoutMs: form.connectTimeoutMs,
    readTimeoutMs: form.readTimeoutMs,
    credentialId: form.credentialId
  }
  if (editing.value) {
    await api.updateEnvironment(editing.value, payload)
    ElMessage.success('环境已更新')
  } else {
    await api.createEnvironment(payload)
    ElMessage.success('环境已创建')
  }
  visible.value = false
  load()
}

async function remove(row: EnvironmentItem) {
  await ElMessageBox.confirm(`确认删除环境「${row.name}」？`, '提示', { type: 'warning' })
  try {
    await api.deleteEnvironment(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 6px;
  line-height: 1.7;
}
</style>
