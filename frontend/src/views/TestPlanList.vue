<template>
  <div>
    <div class="page-toolbar">
      <h3>测试计划</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建测试计划
      </el-button>
    </div>

    <el-table :data="testPlans" v-loading="loading" stripe empty-text="暂无测试计划，点击右上角新建">
      <el-table-column prop="name" label="计划名" min-width="180" show-overflow-tooltip />
      <el-table-column prop="itemCount" label="场景数" width="90" />
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/test-plans/${row.id}`)">详情</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" title="新建测试计划" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="计划名" required>
          <el-input v-model="form.name" placeholder="如 上线前回归计划" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="性能场景">
          <el-select v-model="form.scenarioIds" multiple placeholder="选择要关联的性能场景" style="width: 100%">
            <el-option v-for="p in plans" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
          <div class="hint" v-if="plans.length === 0">暂无性能场景，请先在「性能测试 → 性能场景」创建。</div>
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
import type { PlanItem, TestPlanItem } from '../types'

const testPlans = ref<TestPlanItem[]>([])
const plans = ref<PlanItem[]>([])
const loading = ref(false)
const visible = ref(false)

const form = reactive({ name: '', description: '', scenarioIds: [] as string[] })

function openCreate() {
  Object.assign(form, { name: '', description: '', scenarioIds: [] })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    testPlans.value = await api.listTestPlans()
    plans.value = await api.listPlans()
  } finally {
    loading.value = false
  }
}

async function save() {
  await api.createTestPlan({ name: form.name, description: form.description || undefined, scenarioIds: form.scenarioIds })
  ElMessage.success('测试计划已创建')
  visible.value = false
  load()
}

async function remove(row: TestPlanItem) {
  await ElMessageBox.confirm(`确认删除测试计划「${row.name}」？`, '提示', { type: 'warning' })
  await api.deleteTestPlan(row.id)
  ElMessage.success('已删除')
  load()
}

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
</style>
