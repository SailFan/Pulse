<template>
  <div class="ai-page">
    <div class="page-toolbar">
      <div>
        <h3 style="margin: 0">AI 助手</h3>
        <div class="subtitle">对话管理接口与用例集合 · 模型可调用平台工具（查询 / 新增 / 编辑）</div>
      </div>
      <div class="head-actions">
        <el-select v-model="credentialId" placeholder="选择大模型凭证" style="width: 300px">
          <el-option v-for="c in credentials" :key="c.id" :label="`${c.name}（${c.model || '未配置模型'}）`" :value="c.id" />
        </el-select>
        <el-button @click="loadCredentials">刷新凭证</el-button>
        <el-button @click="clearChat">清空对话</el-button>
      </div>
    </div>

    <div v-if="credentials.length === 0" class="no-cred">
      还没有可用的大模型凭证，请到「公共资源 → 凭证管理」新建：类型选 <b>API Key</b>，填写 endpoint（如
      <code>https://api.moonshot.cn/v1/chat/completions</code>）、API Key 和模型（如 <code>kimi-k2.6</code>）。
    </div>

    <el-card class="chat-card" body-style="padding: 0">
      <div ref="listRef" class="messages">
        <div v-if="messages.length === 0" class="welcome">
          <div class="welcome-title">可以直接这样问我</div>
          <ul>
            <li>列出订单服务下的所有接口</li>
            <li>在订单服务创建一个接口：POST /api/orders，body 是 {"sku":"A-01"}</li>
            <li>把「创建订单」加入「下单主流程」用例集合</li>
            <li>把「查询订单」的路径改成 /order/detail</li>
          </ul>
          <div class="welcome-tip">模型会先查询平台数据，再执行新增/修改；所有变更都会落库，可在接口管理中查看。</div>
        </div>

        <div v-for="(m, i) in messages" :key="i" :class="['msg', m.role]">
          <div class="avatar">{{ m.role === 'user' ? '我' : 'AI' }}</div>
          <div class="bubble">
            <pre class="content">{{ m.content }}</pre>

            <el-collapse v-if="m.tools && m.tools.length" class="tools">
              <el-collapse-item :title="`工具调用 ${m.tools.length} 次`">
                <div v-for="(t, ti) in m.tools" :key="ti" class="tool">
                  <el-tag size="small" :type="t.success ? 'success' : 'danger'">
                    {{ t.name }} · {{ t.success ? '成功' : '失败' }}
                  </el-tag>
                  <div class="tool-line">参数：{{ t.arguments }}</div>
                  <div class="tool-line">结果：{{ t.result }}</div>
                </div>
              </el-collapse-item>
            </el-collapse>

            <div class="msg-actions">
              <el-button link size="small" @click="copy(m.content)">复制</el-button>
            </div>
          </div>
        </div>

        <div v-if="sending" class="msg assistant">
          <div class="avatar">AI</div>
          <div class="bubble thinking">正在思考 / 调用工具，请稍候…</div>
        </div>
      </div>

      <div class="composer">
        <el-input v-model="input" type="textarea" :autosize="{ minRows: 3, maxRows: 10 }" resize="none"
          placeholder="描述你的需求…（Ctrl + Enter 发送）"
          @keydown.ctrl.enter.prevent="send" @keydown.meta.enter.prevent="send" />
        <div class="composer-actions">
          <el-button link @click="editorVisible = true">长文本编辑</el-button>
          <span class="count">{{ input.length }} 字</span>
          <el-button type="primary" :loading="sending" :disabled="!input.trim() || !credentialId" @click="send">
            发送
          </el-button>
        </div>
      </div>
    </el-card>

    <el-dialog v-model="editorVisible" title="长文本编辑" width="80%" top="4vh">
      <el-input v-model="input" type="textarea" :rows="24" resize="none" />
      <template #footer>
        <el-button @click="editorVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import type { AiChatMessage, CredentialItem } from '../types'

const credentials = ref<CredentialItem[]>([])
const credentialId = ref<string>()
const messages = ref<AiChatMessage[]>([])
const input = ref('')
const sending = ref(false)
const editorVisible = ref(false)
const listRef = ref<HTMLElement>()

async function loadCredentials() {
  credentials.value = await api.listCredentials()
  const ai = credentials.value.filter((c) => c.endpoint && c.model)
  if (!credentialId.value) {
    credentialId.value = (ai[0] || credentials.value[0])?.id
  }
}

async function send() {
  const text = input.value.trim()
  if (!text || sending.value) return
  if (!credentialId.value) {
    ElMessage.warning('请先选择大模型凭证')
    return
  }
  messages.value.push({ role: 'user', content: text })
  input.value = ''
  await scrollBottom()
  sending.value = true
  try {
    const history = messages.value.map((m) => ({ role: m.role, content: m.content }))
    const res = await api.aiChat({ credentialId: credentialId.value, messages: history })
    messages.value.push({ role: 'assistant', content: res.content, tools: res.tools })
  } catch (e: any) {
    messages.value.push({ role: 'assistant', content: `请求失败：${e.message || '未知错误'}` })
  } finally {
    sending.value = false
    await scrollBottom()
  }
}

async function scrollBottom() {
  await nextTick()
  if (listRef.value) {
    listRef.value.scrollTop = listRef.value.scrollHeight
  }
}

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.error('复制失败，请手动选择文本')
  }
}

async function clearChat() {
  if (messages.value.length === 0) return
  await ElMessageBox.confirm('确认清空当前对话？', '提示', { type: 'warning' })
  messages.value = []
}

onMounted(loadCredentials)
</script>

<style scoped>
.ai-page {
  display: flex;
  flex-direction: column;
  height: 100%;
}
.subtitle {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.head-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.no-cred {
  background: #fef0f0;
  color: #f56c6c;
  border: 1px solid #fde2e2;
  border-radius: 6px;
  padding: 10px 14px;
  font-size: 13px;
  margin-bottom: 10px;
  line-height: 1.7;
}
.chat-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.messages {
  flex: 1;
  overflow-y: auto;
  padding: 18px 20px;
  background: #fafbfc;
  min-height: 320px;
}
.welcome {
  max-width: 620px;
  margin: 40px auto;
  color: #606266;
  font-size: 14px;
  line-height: 1.9;
}
.welcome-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.welcome ul {
  margin: 0 0 10px 18px;
  padding: 0;
}
.welcome-tip {
  font-size: 12px;
  color: #909399;
}
.msg {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  align-items: flex-start;
}
.msg.user {
  flex-direction: row-reverse;
}
.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  flex: 0 0 32px;
}
.msg.user .avatar {
  background: #67c23a;
}
.bubble {
  max-width: 78%;
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 10px;
  padding: 10px 14px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.03);
}
.msg.user .bubble {
  background: #ecf5ff;
  border-color: #d9ecff;
}
.content {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13.5px;
  line-height: 1.75;
  color: #303133;
}
.thinking {
  color: #909399;
  font-size: 13px;
}
.tools {
  margin-top: 8px;
  border-top: 1px dashed #ebeef5;
  padding-top: 6px;
}
.tool {
  padding: 6px 0;
  font-size: 12px;
  color: #606266;
}
.tool-line {
  margin-top: 4px;
  white-space: pre-wrap;
  word-break: break-all;
  color: #909399;
}
.msg-actions {
  text-align: right;
  margin-top: 4px;
}
.composer {
  border-top: 1px solid #ebeef5;
  padding: 10px 14px 12px;
  background: #fff;
}
.composer-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
}
.composer-actions .count {
  margin-left: auto;
  color: #c0c4cc;
  font-size: 12px;
}
</style>
