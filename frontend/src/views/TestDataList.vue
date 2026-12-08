<template>
  <div>
    <div class="page-toolbar">
      <h3>测试数据管理</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建数据
      </el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe empty-text="暂无测试数据">
      <el-table-column prop="name" label="名称" min-width="160" show-overflow-tooltip />
      <el-table-column prop="dataType" label="类型" width="100" />
      <el-table-column prop="contentLength" label="大小(字符)" width="120" />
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

    <el-dialog v-model="visible" :title="editing ? '编辑数据' : '新建数据'" width="640px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 用户账号数据集" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.dataType" style="width: 100%">
            <el-option label="CSV" value="CSV" />
            <el-option label="JSON" value="JSON" />
            <el-option label="TEXT" value="TEXT" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="10" placeholder="数据内容（CSV / JSON / 文本）" />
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
import type { TestDataItem } from '../types'

const list = ref<TestDataItem[]>([])
const loading = ref(false)
const visible = ref(false)
const editing = ref<string | null>(null)

const form = reactive({ name: '', dataType: 'CSV', description: '', content: '' })

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

function openCreate() {
  editing.value = null
  Object.assign(form, { name: '', dataType: 'CSV', description: '', content: '' })
  visible.value = true
}

async function openEdit(row: TestDataItem) {
  const detail = await api.getTestData(row.id)
  editing.value = row.id
  Object.assign(form, { name: detail.name, dataType: detail.dataType, description: detail.description || '', content: detail.content || '' })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    list.value = await api.listTestData()
  } finally {
    loading.value = false
  }
}

async function save() {
  const payload = { name: form.name, dataType: form.dataType, description: form.description || undefined, content: form.content }
  if (editing.value) {
    await api.updateTestData(editing.value, payload)
    ElMessage.success('已更新')
  } else {
    await api.createTestData(payload)
    ElMessage.success('已创建')
  }
  visible.value = false
  load()
}

async function remove(row: TestDataItem) {
  await ElMessageBox.confirm(`确认删除「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteTestData(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
