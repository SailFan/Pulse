<template>
  <div>
    <div class="page-toolbar">
      <h3>测试计划</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新建测试计划
      </el-button>
    </div>

    <el-table :data="testPlans" v-loading="loading" stripe empty-text="暂无测试计划，点击右上角新建">
      <el-table-column prop="name" label="计划名" min-width="170" show-overflow-tooltip />
      <el-table-column label="类型" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="typeTag(row.planType)">{{ typeText(row.planType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="itemCount" label="项数" width="70" />
      <el-table-column label="定时任务" width="150">
        <template #default="{ row }">
          <template v-if="row.scheduleEnabled">
            <el-tag size="small" type="success">运行中</el-tag>
            <span class="cron">{{ row.scheduleCron }}</span>
          </template>
          <span v-else class="muted">未启用</span>
        </template>
      </el-table-column>
      <el-table-column label="上次定时" width="170">
        <template #default="{ row }">{{ row.lastTriggeredAt ? fmt(row.lastTriggeredAt) : '-' }}</template>
      </el-table-column>
      <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/test-plans/${row.id}`)">详情</el-button>
          <el-button link type="warning" @click="openSchedule(row)">定时</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" title="新建测试计划" width="680px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="计划名" required>
          <el-input v-model="form.name" placeholder="如 上线前回归计划" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" placeholder="可选" />
        </el-form-item>
        <el-form-item label="执行环境">
          <el-select v-model="form.environmentId" clearable placeholder="接口 / UI 计划需要环境（提供 baseUrl）" style="width: 100%">
            <el-option v-for="e in environments" :key="e.id" :label="`${e.name}（${e.baseUrl}）`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划内容">
          <div style="width: 100%">
            <div v-for="(item, idx) in form.items" :key="idx" class="item-row">
              <el-select v-model="item.itemType" style="width: 120px" @change="item.refId = ''">
                <el-option label="性能场景" value="PERF" />
                <el-option label="接口集合" value="API" />
                <el-option label="UI 用例" value="UI" />
              </el-select>
              <el-select v-model="item.refId" filterable placeholder="选择关联项" style="flex: 1">
                <el-option v-for="opt in refOptions(item.itemType)" :key="opt.id" :label="opt.name" :value="opt.id" />
              </el-select>
              <el-button link type="danger" @click="form.items.splice(idx, 1)">删除</el-button>
            </div>
            <el-button size="small" @click="addItem">+ 添加计划项</el-button>
            <div v-if="form.items.length === 0" class="hint">可关联性能场景、接口集合、UI 用例（可混合）</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :disabled="!form.name" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="scheduleVisible" :title="`定时任务 - ${scheduleForm.name}`" width="560px">
      <div v-if="!supportsSchedule" class="hint">
        当前计划类型为「{{ typeText(scheduleForm.planType) }}」，只有接口 / UI 类型的计划支持定时任务。
      </div>
      <template v-else>
        <el-form label-width="90px">
          <el-form-item label="启用定时">
            <el-switch v-model="scheduleForm.enabled" />
          </el-form-item>
          <el-form-item label="Cron">
            <el-input v-model="scheduleForm.cron" placeholder="如 0 2 * * *" :disabled="!scheduleForm.enabled" />
            <div class="hint">Spring 5 段表达式：分 时 日 月 周。常用：每分钟 <code>* * * * *</code>，每天 2 点 <code>0 2 * * *</code>。</div>
          </el-form-item>
          <el-form-item label="快捷">
            <div class="presets">
              <el-button size="small" @click="scheduleForm.cron = '* * * * *'">每分钟</el-button>
              <el-button size="small" @click="scheduleForm.cron = '0 * * * *'">每小时</el-button>
              <el-button size="small" @click="scheduleForm.cron = '0 2 * * *'">每天 02:00</el-button>
              <el-button size="small" @click="scheduleForm.cron = '0 9 * * 1-5'">工作日 09:00</el-button>
            </div>
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon
          title="平台每 30 秒检查一次，到点触发计划中的接口集合 / UI 用例；同一计划不会并发触发。" />
      </template>
      <template #footer>
        <el-button @click="scheduleVisible = false">取消</el-button>
        <el-button v-if="supportsSchedule" type="primary" @click="saveSchedule">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { ApiCollection, EnvironmentItem, PlanItem, TestPlanItem, UiCase } from '../types'

const testPlans = ref<TestPlanItem[]>([])
const plans = ref<PlanItem[]>([])
const collections = ref<ApiCollection[]>([])
const uiCases = ref<UiCase[]>([])
const environments = ref<EnvironmentItem[]>([])
const loading = ref(false)
const visible = ref(false)

interface PlanItemForm {
  itemType: string
  refId: string
}

const form = reactive({
  name: '',
  description: '',
  environmentId: undefined as string | undefined,
  items: [] as PlanItemForm[]
})

const scheduleVisible = ref(false)
const scheduleForm = reactive({
  id: '',
  name: '',
  planType: '',
  enabled: false,
  cron: '0 2 * * *'
})
const supportsSchedule = computed(() => ['API', 'UI', 'MIXED'].includes(scheduleForm.planType))

function addItem() {
  form.items.push({ itemType: 'PERF', refId: '' })
}

function refOptions(type: string) {
  if (type === 'API') return collections.value
  if (type === 'UI') return uiCases.value
  return plans.value
}

function openCreate() {
  Object.assign(form, { name: '', description: '', environmentId: undefined, items: [] as PlanItemForm[] })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    testPlans.value = await api.listTestPlans()
    plans.value = await api.listPlans()
    collections.value = await api.listApiCollections()
    uiCases.value = await api.listUiCases()
    environments.value = await api.listEnvironments()
  } finally {
    loading.value = false
  }
}

async function save() {
  const items = form.items.filter((i) => i.refId)
  await api.createTestPlan({
    name: form.name,
    description: form.description || undefined,
    environmentId: form.environmentId,
    items
  })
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

function openSchedule(row: TestPlanItem) {
  Object.assign(scheduleForm, {
    id: row.id,
    name: row.name,
    planType: row.planType,
    enabled: !!row.scheduleEnabled,
    cron: row.scheduleCron || '0 2 * * *'
  })
  scheduleVisible.value = true
}

async function saveSchedule() {
  try {
    await api.scheduleTestPlan(scheduleForm.id, {
      enabled: scheduleForm.enabled,
      cron: scheduleForm.enabled ? scheduleForm.cron : undefined
    })
    ElMessage.success(scheduleForm.enabled ? '定时任务已保存' : '定时任务已关闭')
    scheduleVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e.response?.data?.message || e.message || '保存失败')
  }
}

const typeText = (t: string) =>
  (({ PERF: '性能', API: '接口', UI: 'UI', MIXED: '混合', EMPTY: '空' }) as Record<string, string>)[t] || t
const typeTag = (t: string): any =>
  (({ PERF: 'primary', API: 'success', UI: 'warning', MIXED: 'info', EMPTY: 'info' }) as Record<string, any>)[t] || 'info'
const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

onMounted(load)
</script>

<style scoped>
.hint {
  font-size: 12px;
  color: #909399;
  margin-top: 6px;
}
.item-row {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}
.presets {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.cron {
  margin-left: 6px;
  font-size: 12px;
  color: #909399;
}
.muted {
  color: #c0c4cc;
}
</style>
