<template>
  <div>
    <div class="page-toolbar">
      <div>
        <h3 style="margin: 0">UI Runner 管理</h3>
        <div class="subtitle">独立 UI 自动化执行节点（Playwright），与 Injector 同样的注册与心跳模式</div>
      </div>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>注册 Runner
      </el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无 Runner，点击右上角注册">
      <el-table-column prop="name" label="名称" min-width="150" show-overflow-tooltip />
      <el-table-column prop="baseUrl" label="地址" min-width="200" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'ONLINE' ? 'success' : 'danger'">
            {{ row.status === 'ONLINE' ? '在线' : '离线' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="浏览器 / 版本" width="180">
        <template #default="{ row }">{{ row.browser || '-' }} {{ row.version ? '/ ' + row.version : '' }}</template>
      </el-table-column>
      <el-table-column label="CPU" width="80">
        <template #default="{ row }">{{ row.systemCpu != null ? row.systemCpu.toFixed(1) + '%' : '-' }}</template>
      </el-table-column>
      <el-table-column label="内存" width="160">
        <template #default="{ row }">{{ memText(row) }}</template>
      </el-table-column>
      <el-table-column label="最后心跳" width="170">
        <template #default="{ row }">{{ fmt(row.lastHeartbeat) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="editing ? '编辑 Runner' : '注册 Runner'" width="520px">
      <el-form label-width="80px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 本机 Runner" />
        </el-form-item>
        <el-form-item label="地址" required>
          <el-input v-model="form.baseUrl" placeholder="http://localhost:9090" />
          <div class="hint">Runner 启动后会暴露 /api/info 与 /api/run，平台每 10 秒心跳一次。</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name || !form.baseUrl" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { UiRunnerItem } from '../types'

const list = ref<UiRunnerItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)
const form = reactive({ name: '', baseUrl: '' })

async function load() {
  loading.value = true
  try {
    list.value = await api.listUiRunners()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', baseUrl: 'http://localhost:9090' })
  visible.value = true
}

function openEdit(row: UiRunnerItem) {
  editing.value = row.id
  Object.assign(form, { name: row.name, baseUrl: row.baseUrl })
  visible.value = true
}

async function save() {
  const payload = { name: form.name, baseUrl: form.baseUrl }
  if (editing.value) {
    await api.updateUiRunner(editing.value, payload)
    ElMessage.success('已更新')
  } else {
    await api.createUiRunner(payload)
    ElMessage.success('已注册')
  }
  visible.value = false
  load()
}

async function remove(row: UiRunnerItem) {
  await ElMessageBox.confirm(`确认删除 Runner「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteUiRunner(row.id)
  ElMessage.success('已删除')
  load()
}

function memText(row: UiRunnerItem) {
  if (row.memUsedBytes == null || row.memTotalBytes == null) return '-'
  const used = (row.memUsedBytes / 1024 / 1024 / 1024).toFixed(1)
  const total = (row.memTotalBytes / 1024 / 1024 / 1024).toFixed(1)
  return `${used} / ${total} GB`
}

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

let timer: number | undefined
onMounted(() => {
  load()
  timer = window.setInterval(load, 10000)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<style scoped>
.subtitle {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  line-height: 1.7;
}
</style>
