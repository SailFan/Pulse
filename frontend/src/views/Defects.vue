<template>
  <div>
    <div class="page-toolbar">
      <h3>缺陷管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>提交缺陷
      </el-button>
    </div>

    <el-table :data="defects" v-loading="loading" stripe empty-text="暂无缺陷">
      <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
      <el-table-column label="严重程度" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="severityType(row.severity)">{{ severityText(row.severity) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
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

    <el-dialog v-model="visible" :title="editing ? '编辑缺陷' : '提交缺陷'" width="600px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" placeholder="如 300并发下 p95 超阈值" />
        </el-form-item>
        <el-form-item label="严重程度" required>
          <el-select v-model="form.severity" style="width: 100%">
            <el-option label="阻断 BLOCKER" value="BLOCKER" />
            <el-option label="严重 CRITICAL" value="CRITICAL" />
            <el-option label="主要 MAJOR" value="MAJOR" />
            <el-option label="次要 MINOR" value="MINOR" />
            <el-option label="轻微 TRIVIAL" value="TRIVIAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="待处理 OPEN" value="OPEN" />
            <el-option label="处理中 IN_PROGRESS" value="IN_PROGRESS" />
            <el-option label="已解决 RESOLVED" value="RESOLVED" />
            <el-option label="已关闭 CLOSED" value="CLOSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="4" placeholder="现象、复现步骤等（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.title" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { DefectItem } from '../types'

const defects = ref<DefectItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)

const form = reactive({ title: '', description: '', severity: 'MAJOR', status: 'OPEN' })

const severityText = (s: string) =>
  (({ BLOCKER: '阻断', CRITICAL: '严重', MAJOR: '主要', MINOR: '次要', TRIVIAL: '轻微' }) as Record<string, string>)[s] || s
const severityType = (s: string): any =>
  (({ BLOCKER: 'danger', CRITICAL: 'danger', MAJOR: 'warning', MINOR: 'info', TRIVIAL: 'info' }) as Record<string, any>)[s] || 'info'
const statusText = (s: string) =>
  (({ OPEN: '待处理', IN_PROGRESS: '处理中', RESOLVED: '已解决', CLOSED: '已关闭' }) as Record<string, string>)[s] || s
const statusType = (s: string): any =>
  (({ OPEN: 'danger', IN_PROGRESS: 'warning', RESOLVED: 'success', CLOSED: 'info' }) as Record<string, any>)[s] || 'info'

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

function openCreate() {
  editing.value = null
  Object.assign(form, { title: '', description: '', severity: 'MAJOR', status: 'OPEN' })
  visible.value = true
}

function openEdit(row: DefectItem) {
  editing.value = row.id
  Object.assign(form, { title: row.title, description: row.description || '', severity: row.severity, status: row.status })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    defects.value = await api.listDefects()
  } finally {
    loading.value = false
  }
}

async function save() {
  const payload = { title: form.title, description: form.description || undefined, severity: form.severity, status: form.status }
  if (editing.value) {
    await api.updateDefect(editing.value, payload)
    ElMessage.success('缺陷已更新')
  } else {
    await api.createDefect(payload)
    ElMessage.success('缺陷已提交')
  }
  visible.value = false
  load()
}

async function remove(row: DefectItem) {
  await ElMessageBox.confirm(`确认删除缺陷「${row.title}」？`, '提示', { type: 'warning' })
  await api.deleteDefect(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
