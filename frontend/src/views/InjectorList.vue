<template>
  <div>
    <div class="page-toolbar">
      <h3>Injector 管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>注册 Injector
      </el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无 Injector，点击右上角注册">
      <el-table-column prop="name" label="名称" min-width="130" show-overflow-tooltip />
      <el-table-column prop="baseUrl" label="地址" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ONLINE' ? 'success' : 'info'" size="small">
            {{ row.status === 'ONLINE' ? '在线' : '离线' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="CPU" width="120">
        <template #default="{ row }">
          <el-progress v-if="row.systemCpu != null" :percentage="Math.min(Math.round(row.systemCpu), 100)"
            :stroke-width="8" :status="row.systemCpu > 85 ? 'exception' : undefined" />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="内存" width="100">
        <template #default="{ row }">
          <span v-if="row.memUsedBytes != null && row.memTotalBytes">{{ memPct(row) }}%</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="网卡(RX/TX)" width="140">
        <template #default="{ row }">
          <span v-if="row.netRxBps != null">{{ kbps(row.netRxBps) }} / {{ kbps(row.netTxBps) }}</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="文件句柄" width="90">
        <template #default="{ row }">{{ row.openFiles ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="心跳时间" width="170">
        <template #default="{ row }">{{ row.lastHeartbeat ? fmt(row.lastHeartbeat) : '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="editing ? '编辑 Injector' : '注册 Injector'" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 压测机-1" />
        </el-form-item>
        <el-form-item label="地址" required>
          <el-input v-model="form.baseUrl" placeholder="如 http://localhost:8090" />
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
import type { InjectorItem } from '../types'

const list = ref<InjectorItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)

const form = reactive({ name: '', baseUrl: '' })

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')
const memPct = (r: InjectorItem) => (r.memTotalBytes ? Math.round(((r.memUsedBytes || 0) / r.memTotalBytes) * 100) : 0)
const kbps = (bps?: number) => (bps == null ? '-' : (bps / 1024).toFixed(1) + 'K/s')

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', baseUrl: '' })
  visible.value = true
}

function openEdit(row: InjectorItem) {
  editing.value = row.id
  Object.assign(form, { name: row.name, baseUrl: row.baseUrl })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    list.value = await api.listInjectors()
  } finally {
    loading.value = false
  }
}

async function save() {
  if (editing.value) {
    await api.updateInjector(editing.value, { ...form })
    ElMessage.success('已更新')
  } else {
    await api.createInjector({ ...form })
    ElMessage.success('已注册')
  }
  visible.value = false
  load()
}

async function remove(row: InjectorItem) {
  await ElMessageBox.confirm(`确认删除 Injector「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteInjector(row.id)
  ElMessage.success('已删除')
  load()
}

let timer: number | undefined
onMounted(() => {
  load()
  timer = window.setInterval(load, 5000)
})
onUnmounted(() => window.clearInterval(timer))
</script>
