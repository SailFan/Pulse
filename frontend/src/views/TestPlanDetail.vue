<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <h3>{{ detail ? detail.name : '测试计划详情' }}</h3>
      <div>
        <el-button @click="$router.push('/test-plans')">返回列表</el-button>
        <el-button type="primary" :disabled="!detail || detail.items.length === 0" @click="openRun">
          <el-icon style="margin-right: 4px"><VideoPlay /></el-icon>执行计划
        </el-button>
      </div>
    </div>

    <el-descriptions v-if="detail" :column="3" border style="margin-bottom: 16px">
      <el-descriptions-item label="场景数">{{ detail.items.length }}</el-descriptions-item>
      <el-descriptions-item label="创建时间">{{ fmt(detail.createdAt) }}</el-descriptions-item>
      <el-descriptions-item label="描述">{{ detail.description || '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-card>
      <template #header>关联的测试项</template>
      <el-table :data="detail?.items || []" stripe empty-text="暂无关联场景">
        <el-table-column label="顺序" width="80">
          <template #default="{ row }">{{ row.seq + 1 }}</template>
        </el-table-column>
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="row.itemType === 'PERF' ? 'primary' : 'info'">{{ itemTypeText(row.itemType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="refName" label="场景名" min-width="220" show-overflow-tooltip />
      </el-table>
    </el-card>

    <el-dialog v-model="runVisible" title="执行测试计划" width="480px">
      <el-form :model="runForm" label-width="120px">
        <el-form-item label="压力模型" required>
          <el-radio-group v-model="runForm.loadModel">
            <el-radio-button value="CONCURRENT">固定并发</el-radio-button>
            <el-radio-button value="RPS">目标 RPS</el-radio-button>
            <el-radio-button value="STEPS">阶梯加压</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="并发用户数" required>
          <el-input-number v-model="runForm.concurrency" :min="1" :max="1000000" :step="10" />
        </el-form-item>
        <el-form-item label="持续时长(秒)" required>
          <el-input-number v-model="runForm.durationSeconds" :min="1" :max="86400" :step="10" />
        </el-form-item>
        <el-form-item label="爬坡时长(秒)">
          <el-input-number v-model="runForm.rampSeconds" :min="0" :max="3600" :step="5" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="runVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="run">执行</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import type { TestPlanDetail } from '../types'

const props = defineProps<{ id: string }>()
const router = useRouter()

const detail = ref<TestPlanDetail | null>(null)
const loading = ref(false)
const submitting = ref(false)
const runVisible = ref(false)

const runForm = reactive({ loadModel: 'CONCURRENT', concurrency: 100, durationSeconds: 60, rampSeconds: 10 })

const itemTypeText = (t: string) =>
  (({ PERF: '性能场景', API: '接口用例', UI: 'UI 用例' }) as Record<string, string>)[t] || t

const fmt = (iso?: string) => (iso ? new Date(iso).toLocaleString('zh-CN', { hour12: false }) : '-')

async function load() {
  loading.value = true
  try {
    detail.value = await api.getTestPlan(props.id)
  } finally {
    loading.value = false
  }
}

function openRun() {
  runVisible.value = true
}

async function run() {
  submitting.value = true
  try {
    const tasks = await api.runTestPlan(props.id, { ...runForm })
    ElMessage.success(`已提交 ${tasks.length} 个执行任务`)
    runVisible.value = false
    router.push('/tasks')
  } catch (e: any) {
    ElMessage.error(e.message || '执行失败')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>
