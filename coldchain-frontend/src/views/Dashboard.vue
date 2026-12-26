<template>
  <div class="page-container">
    <div class="page-title">运输概览</div>
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6" v-for="card in stats" :key="card.label">
        <div class="stat-card">
          <el-icon :size="28" :color="card.color"><component :is="card.icon" /></el-icon>
          <div class="stat-body">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top:16px">
      <el-col :span="14">
        <div class="card">
          <div class="card-title">各车辆异常事件对比</div>
          <VehicleCompareChart :data="vehicleData" height="320px" />
        </div>
      </el-col>
      <el-col :span="10">
        <div class="card">
          <div class="card-title">各批次货损率</div>
          <BatchDamageChart :data="batchData" height="320px" />
        </div>
      </el-col>
    </el-row>

    <div class="card" style="margin-top:16px">
      <div class="card-title">最近运输任务</div>
      <el-table :data="recentTasks" border size="default">
        <el-table-column prop="taskNo" label="任务编号" width="160" />
        <el-table-column prop="plateNo" label="车辆" width="120" />
        <el-table-column prop="driverName" label="司机" width="100" />
        <el-table-column prop="actualDeparture" label="实际发车" width="170" />
        <el-table-column prop="actualArrival" label="实际到达" width="170" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag :type="statusType(row.status)" effect="light" size="small">{{ statusText(row.status) }}</el-tag></template>
        </el-table-column>
      </el-table>
    </div>

    <!-- AI 智能问答悬浮窗 -->
    <div v-if="isAdmin" class="ai-fab" @click="showChat = !showChat">
      <el-icon :size="22"><ChatDotRound /></el-icon>
    </div>

    <transition name="ai-slide">
      <div v-if="isAdmin && showChat" class="ai-chat-window">
        <div class="ai-chat-header">
          <span>AI 智能助手</span>
          <el-icon class="ai-close" @click="showChat = false"><Close /></el-icon>
        </div>
        <div class="ai-chat-toolbar">
          <span class="ai-toolbar-label">模型</span>
          <el-select v-model="aiModel" size="small" style="width:160px" placeholder="选择模型" :disabled="aiLoading">
            <el-option v-for="m in aiModels" :key="m" :label="m" :value="m" />
          </el-select>
          <el-button
            class="ai-clear-btn"
            size="small"
            text
            :icon="Delete"
            :disabled="!messages.length || aiLoading"
            @click="onClearHistory">清空历史</el-button>
        </div>
        <div class="ai-chat-body" ref="chatBody">
          <div class="ai-msg ai-bot">
            <div class="ai-msg-content">你好！我是AI分析助手，我可以基于系统数据库中的批次、任务、车辆、异常、指标等数据回答你的问题。试试问我"有多少未处理的异常？"或"哪个批次货损率最高？"</div>
          </div>
          <div v-for="(msg, i) in messages" :key="i" class="ai-msg" :class="msg.role === 'user' ? 'ai-user' : 'ai-bot'">
            <div class="ai-msg-content">
              <div v-if="msg.thinking" class="ai-thinking">
                <div class="ai-thinking-head" @click="msg.showThinking = !msg.showThinking">
                  <el-icon :size="12"><ArrowRight v-if="!msg.showThinking" /><ArrowDown v-else /></el-icon>
                  <span>思考过程</span>
                  <span v-if="msg.streaming" class="ai-thinking-live">思考中</span>
                </div>
                <div v-if="msg.showThinking" class="ai-thinking-body">{{ msg.thinking }}</div>
              </div>
              <div v-if="msg.content">{{ msg.content }}</div>
              <div v-else-if="msg.streaming" class="ai-typing">{{ msg.thinking ? '正在整理回答...' : '正在思考...' }}</div>
            </div>
          </div>
        </div>
        <div class="ai-chat-footer">
          <el-input
            v-model="inputText"
            placeholder="输入问题..."
            @keyup.enter="onSend"
            :disabled="aiLoading"
            clearable>
            <template #append>
              <el-button :icon="Promotion" :loading="aiLoading" @click="onSend" />
            </template>
          </el-input>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, markRaw, nextTick, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Box, Van, Warning, TrendCharts, Files, ChatDotRound, Close, Promotion, Delete, ArrowRight, ArrowDown } from '@element-plus/icons-vue'
import { batchApi, vehicleApi, taskApi, driverApi, exceptionApi, analysisApi, aiApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import VehicleCompareChart from '@/components/VehicleCompareChart.vue'
import BatchDamageChart from '@/components/BatchDamageChart.vue'

const stats = reactive([
  { label: '农产品批次', value: 0, icon: markRaw(Box), color: '#2E5C8A' },
  { label: '运输车辆', value: 0, icon: markRaw(Van), color: '#5B8FB9' },
  { label: '运输任务', value: 0, icon: markRaw(Files), color: '#67A33A' },
  { label: '质量异常', value: 0, icon: markRaw(Warning), color: '#C45A5A' }
])

const vehicleData = ref([])
const batchData = ref([])
const recentTasks = ref([])
const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')

// AI 问答
const AI_HISTORY_KEY = 'coldchain-ai-history'
const AI_MODEL_KEY = 'coldchain-ai-model'
const showChat = ref(false)
const inputText = ref('')
const aiLoading = ref(false)
const messages = ref([])
const chatBody = ref(null)
const aiModels = ref([])
const aiModel = ref(localStorage.getItem(AI_MODEL_KEY) || '')

onMounted(async () => {
  try {
    const [batches, vehicles, tasks, exceptions] = await Promise.all([
      batchApi.list(), vehicleApi.list(), taskApi.list(), exceptionApi.page({ pageNum: 1, pageSize: 1 })
    ])
    stats[0].value = batches.data ? batches.data.length : 0
    stats[1].value = vehicles.data ? vehicles.data.length : 0
    stats[2].value = tasks.data ? tasks.data.length : 0
    stats[3].value = exceptions.data ? exceptions.data.total : 0
  } catch (e) { /* ignore */ }

  try {
    const vc = await analysisApi.vehicleCompare()
    vehicleData.value = vc.data || []
  } catch (e) { /* ignore */ }

  try {
    const bd = await analysisApi.batchDamage()
    batchData.value = bd.data || []
  } catch (e) { /* ignore */ }

  try {
    const tp = await taskApi.page({ pageNum: 1, pageSize: 5 })
    recentTasks.value = tp.data ? tp.data.records : []
  } catch (e) { /* ignore */ }

  if (isAdmin.value) {
    loadModels()
    restoreHistory()
  }
})

function statusType(s) { const m = { 'PENDING': 'info', 'IN_TRANSIT': 'warning', 'COMPLETED': 'success', 'EXCEPTION': 'danger' }; return m[s] || 'info' }
function statusText(s) { const m = { 'PENDING': '待发车', 'IN_TRANSIT': '运输中', 'COMPLETED': '已完成', 'EXCEPTION': '异常' }; return m[s] || s || '-' }

async function onSend() {
  const q = inputText.value.trim()
  if (!q || aiLoading.value) return

  // 仅携带最近 8 条已完成对话作为上下文
  const history = messages.value
    .filter(m => m.content)
    .slice(-8)
    .map(m => ({ role: m.role === 'user' ? 'user' : 'assistant', content: m.content }))

  messages.value.push({ role: 'user', content: q, thinking: '' })
  inputText.value = ''
  const bot = reactive({ role: 'bot', content: '', thinking: '', streaming: true, showThinking: true })
  messages.value.push(bot)
  aiLoading.value = true
  await scrollToBottom()

  try {
    await aiApi.chatStream(
      { question: q, model: aiModel.value, history },
      {
        onThinking: (text) => {
          bot.thinking += text
          scrollToBottom()
        },
        onContent: (text) => {
          bot.content += text
          scrollToBottom()
        }
      }
    )
    if (!bot.content && bot.thinking) {
      bot.content = 'AI 仅返回了思考过程，未生成回答，请重试或更换模型。'
    } else if (!bot.content) {
      bot.content = 'AI 未能生成有效回答，请稍后重试。'
    }
  } catch (e) {
    bot.content = '请求失败: ' + e.message
  } finally {
    bot.streaming = false
    bot.showThinking = false
    aiLoading.value = false
    persistHistory()
    await scrollToBottom()
  }
}

async function loadModels() {
  try {
    const res = await aiApi.models()
    aiModels.value = res.data?.models || []
    if (!aiModel.value || !aiModels.value.includes(aiModel.value)) {
      aiModel.value = res.data?.defaultModel || aiModels.value[0] || ''
    }
    localStorage.setItem(AI_MODEL_KEY, aiModel.value)
  } catch (e) { /* ignore */ }
}

function restoreHistory() {
  try {
    const raw = localStorage.getItem(AI_HISTORY_KEY)
    if (raw) {
      messages.value = JSON.parse(raw).map(m => ({
        role: m.role, content: m.content || '', thinking: m.thinking || '',
        streaming: false, showThinking: false
      }))
      scrollToBottom()
    }
  } catch (e) { /* ignore */ }
}

function persistHistory() {
  try {
    const data = messages.value.map(m => ({ role: m.role, content: m.content, thinking: m.thinking || '' }))
    localStorage.setItem(AI_HISTORY_KEY, JSON.stringify(data))
  } catch (e) { /* ignore */ }
}

async function onClearHistory() {
  try {
    await ElMessageBox.confirm('确定清空全部对话记录吗？', '清空历史记录', {
      type: 'warning', confirmButtonText: '清空', cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  messages.value = []
  localStorage.removeItem(AI_HISTORY_KEY)
  ElMessage.success('已清空历史记录')
}

async function scrollToBottom() {
  await nextTick()
  if (chatBody.value) chatBody.value.scrollTop = chatBody.value.scrollHeight
}
</script>

<style scoped>
.stat-row {
  margin-bottom: 0;
}
.stat-card {
  background: #fff;
  border-radius: var(--radius);
  border: 1px solid var(--border);
  box-shadow: var(--shadow);
  padding: 20px;
  display: flex;
  align-items: center;
  gap: 16px;
}
.stat-body {
  flex: 1;
}
.stat-value {
  font-size: 26px;
  font-weight: 600;
  color: var(--text);
}
.stat-label {
  font-size: 13px;
  color: var(--text-secondary);
  margin-top: 4px;
}
.card-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 12px;
}

/* AI 悬浮窗 */
.ai-fab {
  position: fixed;
  right: 32px;
  bottom: 32px;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: var(--primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 4px 16px rgba(46, 92, 138, 0.35);
  z-index: 1000;
  transition: transform 0.2s;
}
.ai-fab:hover {
  transform: scale(1.08);
}

.ai-chat-window {
  position: fixed;
  right: 32px;
  bottom: 96px;
  width: 420px;
  max-width: calc(100vw - 64px);
  height: 520px;
  max-height: calc(100vh - 140px);
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.18);
  display: flex;
  flex-direction: column;
  z-index: 1001;
  overflow: hidden;
}

.ai-chat-header {
  height: 48px;
  background: var(--primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  font-size: 15px;
  font-weight: 600;
  flex-shrink: 0;
}
.ai-close {
  cursor: pointer;
  font-size: 18px;
}

.ai-chat-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  background: #fff;
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}
.ai-toolbar-label {
  font-size: 12px;
  color: var(--text-secondary);
}
.ai-clear-btn {
  margin-left: auto;
  color: var(--text-secondary);
}

.ai-chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  background: #f7f9fc;
}

.ai-msg {
  margin-bottom: 12px;
  display: flex;
}
.ai-msg.ai-user {
  justify-content: flex-end;
}
.ai-msg.ai-bot {
  justify-content: flex-start;
}
.ai-msg-content {
  max-width: 85%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}
.ai-user .ai-msg-content {
  background: var(--primary);
  color: #fff;
  border-bottom-right-radius: 4px;
}
.ai-bot .ai-msg-content {
  background: #fff;
  color: var(--text);
  border: 1px solid var(--border);
  border-bottom-left-radius: 4px;
}
.ai-typing {
  color: var(--text-secondary);
  font-style: italic;
}

.ai-thinking {
  margin-bottom: 8px;
  padding: 6px 10px;
  background: #f5f7fa;
  border-left: 3px solid var(--border);
  border-radius: 6px;
}
.ai-thinking-head {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--text-secondary);
  cursor: pointer;
  user-select: none;
}
.ai-thinking-live {
  color: var(--primary);
}
.ai-thinking-body {
  margin-top: 6px;
  max-height: 140px;
  overflow-y: auto;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
}

.ai-chat-footer {
  padding: 12px 16px;
  border-top: 1px solid var(--border);
  flex-shrink: 0;
}

/* 过渡动画 */
.ai-slide-enter-active,
.ai-slide-leave-active {
  transition: opacity 0.25s, transform 0.25s;
}
.ai-slide-enter-from,
.ai-slide-leave-to {
  opacity: 0;
  transform: translateY(20px);
}
</style>
