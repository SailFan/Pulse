<template>
  <div>
    <div class="page-toolbar">
      <h3>凭证管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建凭证
      </el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无凭证">
      <el-table-column prop="name" label="名称" min-width="160" show-overflow-tooltip />
      <el-table-column label="类型" width="110">
        <template #default="{ row }">
          <el-tag size="small">{{ typeText(row.credentialType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="username" label="用户名" min-width="140" show-overflow-tooltip />
      <el-table-column label="密钥" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.hasSecret" type="success" size="small">已设置</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="AI 模型" width="150">
        <template #default="{ row }">{{ row.model || '-' }}</template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="editing ? '编辑凭证' : '新建凭证'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 测试账号A" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.credentialType" style="width: 100%">
            <el-option label="账号密码 BASIC" value="BASIC" />
            <el-option label="Token TOKEN" value="TOKEN" />
            <el-option label="API Key APIKEY" value="APIKEY" />
            <el-option label="证书 CERT" value="CERT" />
          </el-select>
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="可选" />
        </el-form-item>
        <el-form-item label="API Key / 密钥">
          <el-input v-model="form.secret" type="password" show-password
            :placeholder="editing ? '留空表示不修改' : 'sk-... / 密码 / Token'" />
          <div v-if="form.credentialType === 'APIKEY'" class="hint">
            大模型调用会使用这里的 API Key（配合下方 endpoint 与模型）；也可用于接口鉴权。
          </div>
        </el-form-item>
        <el-form-item label="AI 路径">
          <el-input v-model="form.endpoint" placeholder="AI 凭证用，如 https://api.moonshot.cn/v1/chat/completions（可选）" />
        </el-form-item>
        <el-form-item label="AI 模型">
          <el-input v-model="form.model" placeholder="如 kimi-k2.6（可选）" />
          <el-button v-if="form.credentialType === 'APIKEY' && !form.endpoint" link type="primary"
            @click="fillKimi">填入 Kimi 默认配置</el-button>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { CredentialItem } from '../types'

const list = ref<CredentialItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)

const form = reactive({ name: '', credentialType: 'TOKEN', username: '', secret: '', description: '', endpoint: '', model: '' })

const typeText = (t: string) =>
  (({ BASIC: '账号密码', TOKEN: 'Token', APIKEY: 'API Key', CERT: '证书' }) as Record<string, string>)[t] || t
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

function fillKimi() {
  form.endpoint = 'https://api.moonshot.cn/v1/chat/completions'
  if (!form.model) form.model = 'kimi-k2.6'
}

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', credentialType: 'TOKEN', username: '', secret: '', description: '', endpoint: '', model: '' })
  visible.value = true
}

function openEdit(row: CredentialItem) {
  editing.value = row.id
  Object.assign(form, { name: row.name, credentialType: row.credentialType, username: row.username || '', secret: '', description: row.description || '', endpoint: row.endpoint || '', model: row.model || '' })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    list.value = await api.listCredentials()
  } finally {
    loading.value = false
  }
}

async function save() {
  const payload = {
    name: form.name,
    credentialType: form.credentialType,
    username: form.username || undefined,
    secret: form.secret || undefined,
    description: form.description || undefined,
    endpoint: form.endpoint || undefined,
    model: form.model || undefined
  }
  if (editing.value) {
    await api.updateCredential(editing.value, payload)
    ElMessage.success('已更新')
  } else {
    await api.createCredential(payload)
    ElMessage.success('已创建')
  }
  visible.value = false
  load()
}

async function remove(row: CredentialItem) {
  await ElMessageBox.confirm(`确认删除凭证「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteCredential(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  line-height: 1.7;
}
</style>
