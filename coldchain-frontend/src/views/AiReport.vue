<template>
  <div class="page-container">
    <div class="page-title">AI 智能报告</div>

    <el-row :gutter="16">
      <!-- 左侧: 报告生成与查看 -->
      <el-col :span="14">
        <div class="card">
          <div class="card-title">报告生成</div>
          <el-alert v-if="!isAdmin" title="AI 报告生成仅系统管理员可执行，业务操作员可查看历史报告。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
          <div class="toolbar-left" style="margin-bottom:16px">
            <el-select v-model="taskId" filterable placeholder="选择运输任务" style="width:260px">
              <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
            </el-select>
            <el-button v-if="isAdmin" type="primary" :icon="MagicStick" :loading="generating" @click="onGenerate">生成报告</el-button>
            <el-button :icon="Document" @click="loadReport">查看最新</el-button>
          </div>

          <div v-loading="reportLoading">
            <div v-if="report" class="report-content">
              <div class="report-meta">
                <el-tag size="small">{{ reportTypeText(report.reportType) }}</el-tag>
                <el-tag size="small" type="info" effect="plain">{{ report.modelName || '-' }}</el-tag>
                <span class="meta-time">生成时间: {{ fmt(report.generatedAt) }}</span>
              </div>
              <div class="report-text">{{ report.content }}</div>
            </div>
            <el-empty v-else description="选择任务后生成或查看 AI 报告" />
          </div>
        </div>
      </el-col>

      <!-- 右侧: 历史报告列表 -->
      <el-col :span="10">
        <div class="card">
          <div class="card-title">历史报告</div>
          <el-table :data="reportList" border stripe @row-click="onRowClick" highlight-current-row>
            <el-table-column label="任务ID" width="80"><template #default="{ row }">{{ row.taskId }}</template></el-table-column>
            <el-table-column prop="reportType" label="类型" width="120">
              <template #default="{ row }">{{ reportTypeText(row.reportType) }}</template>
            </el-table-column>
            <el-table-column label="生成时间" width="160"><template #default="{ row }">{{ fmt(row.generatedAt) }}</template></el-table-column>
            <el-table-column label="内容预览" min-width="180">
              <template #default="{ row }">
                <span class="preview-text">{{ (row.content || '').substring(0, 60) }}{{ (row.content || '').length > 60 ? '...' : '' }}</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="hint" style="margin-top:8px">点击行查看完整报告</div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, Document } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { taskApi, aiApi } from '@/api/modules'
import { getUser } from '@/utils/auth'

const tasks = ref([])
const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const taskId = ref(null)
const report = ref(null)
const reportLoading = ref(false)
const generating = ref(false)
const reportList = ref([])

onMounted(async () => {
  const res = await taskApi.list()
  tasks.value = res.data || []
  loadList()
})

async function loadList() {
  try {
    const res = await aiApi.list()
    reportList.value = res.data || []
  } catch (e) { /* ignore */ }
}

async function onGenerate() {
  if (!taskId.value) { ElMessage.warning('请选择运输任务'); return }
  generating.value = true
  try {
    const res = await aiApi.generate(taskId.value)
    report.value = res.data
    ElMessage.success('报告生成成功')
    loadList()
  } finally { generating.value = false }
}

async function loadReport() {
  if (!taskId.value) { ElMessage.warning('请选择运输任务'); return }
  reportLoading.value = true
  try {
    const res = await aiApi.report(taskId.value)
    report.value = res.data
    if (!res.data) ElMessage.info('该任务暂无 AI 报告')
  } finally { reportLoading.value = false }
}

function onRowClick(row) {
  report.value = row
  taskId.value = row.taskId
}

function fmt(t) { return t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-' }
function reportTypeText(t) { const m = { 'TRANSPORT_QUALITY': '运输质量分析', 'QUALITY_ANALYSIS': '质量分析', 'RISK_ASSESSMENT': '风险评估', 'COMPREHENSIVE': '综合报告', 'EXCEPTION': '异常诊断' }; return m[t] || t || '分析报告' }
</script>

<style scoped>
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 16px; }
.report-content {
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--bg-page);
  padding: 16px;
}
.report-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border);
}
.meta-time { font-size: 12px; color: var(--text-secondary); }
.report-text {
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.8;
  font-size: 13px;
  color: var(--text);
}
.preview-text { font-size: 12px; color: var(--text-secondary); }
.hint { font-size: 12px; color: var(--text-placeholder); }
</style>
