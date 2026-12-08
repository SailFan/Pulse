<template>
  <div>
    <div class="page-toolbar">
      <h3>性能场景</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建场景
      </el-button>
    </div>

    <el-table :data="plans" v-loading="loading" stripe empty-text="暂无计划，点击右上角新建">
      <el-table-column prop="name" label="计划名" min-width="180" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column label="脚本" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ scriptName(row.scriptId) }}</template>
      </el-table-column>
      <el-table-column label="环境" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ envName(row.environmentId) }}</template>
      </el-table-column>
      <el-table-column prop="runCount" label="执行次数" width="100" />
      <el-table-column label="创建时间" width="180">
        <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/plans/${row.id}`)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" title="新建测试计划" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="计划名" required>
          <el-input v-model="form.name" placeholder="如 订单接口容量验证" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="脚本" required>
          <el-select v-model="form.scriptId" placeholder="选择脚本" style="width: 100%">
            <el-option v-for="s in scripts" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="环境" required>
          <el-select v-model="form.environmentId" placeholder="选择环境" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name} (${e.type})`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="测试数据">
          <el-select v-model="form.testDataId" placeholder="选择测试数据（CSV feeder，可选）" clearable style="width: 100%">
            <el-option v-for="d in testDataList" :key="d.id" :label="`${d.name} (${d.dataType})`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="p95 阈值(ms)">
          <el-input-number v-model="form.targetP95" :min="0" :step="10" placeholder="可选" />
        </el-form-item>
        <el-form-item label="错误率阈值">
          <el-input-number v-model="form.targetErrorRate" :min="0" :max="1" :step="0.01" :precision="3" placeholder="可选(0~1)" />
        </el-form-item>
        <el-form-item label="监控地址">
          <el-input v-model="form.monitorBaseUrl" placeholder="Prometheus 地址，如 http://localhost:9090（可选）" />
        </el-form-item>
        <el-form-item label="监控指标">
          <el-input v-model="form.monitorQueries" type="textarea" :rows="3"
            placeholder='JSON 数组，如 [{"name":"CPU","expr":"100 - avg(rate(node_cpu_seconds_total{mode=&quot;idle&quot;}[1m]))*100"}]（可选）' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name || !form.scriptId || !form.environmentId" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import type { EnvironmentItem, PlanItem, ScriptItem, TestDataItem } from '../types'

const plans = ref<PlanItem[]>([])
const scripts = ref<ScriptItem[]>([])
const environments = ref<EnvironmentItem[]>([])
const testDataList = ref<TestDataItem[]>([])
const loading = ref(false)
const visible = ref(false)

const form = reactive({
  name: '',
  description: '',
  scriptId: '',
  environmentId: '',
  targetP95: undefined as number | undefined,
  targetErrorRate: undefined as number | undefined,
  monitorBaseUrl: '',
  monitorQueries: '',
  testDataId: undefined as string | undefined
})

const scriptName = (id: string) => scripts.value.find((s) => s.id === id)?.name || id
const envName = (id: string) => {
  const e = environments.value.find((x) => x.id === id)
  return e ? `${e.name} (${e.type})` : id
}

function openCreate() {
  Object.assign(form, { name: '', description: '', scriptId: '', environmentId: '', targetP95: undefined, targetErrorRate: undefined, monitorBaseUrl: '', monitorQueries: '', testDataId: undefined })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    plans.value = await api.listPlans()
    scripts.value = await api.listScripts()
    environments.value = await api.listEnvironments()
    testDataList.value = await api.listTestData()
  } finally {
    loading.value = false
  }
}

async function save() {
  await api.createPlan({ ...form })
  ElMessage.success('计划已创建')
  visible.value = false
  load()
}

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>
