<template>
  <div class="page-container">
    <div class="page-title">批次追踪</div>

    <div class="card">
      <div class="toolbar-left" style="margin-bottom:16px">
        <el-select v-model="batchId" filterable placeholder="选择农产品批次" style="width:280px" @change="load">
          <el-option v-for="b in batches" :key="b.id" :label="b.batchNo + ' - ' + b.productName" :value="b.id" />
        </el-select>
        <el-button type="primary" :icon="Search" :loading="loading" @click="load">追踪</el-button>
        <el-button v-if="trackingData" :icon="Download" @click="onExport">导出追踪结果</el-button>
      </div>

      <div v-if="trackingData">
        <el-row :gutter="16" style="margin-bottom:16px">
          <el-col :span="6"><div class="info-item"><span class="info-lbl">批次号</span><span class="info-val">{{ trackingData.batchNo || '-' }}</span></div></el-col>
          <el-col :span="6"><div class="info-item"><span class="info-lbl">产品名称</span><span class="info-val">{{ trackingData.productName || '-' }}</span></div></el-col>
          <el-col :span="6"><div class="info-item"><span class="info-lbl">批次状态</span>
            <el-tag :type="statusType(trackingData.batchStatus)" effect="light">{{ statusText(trackingData.batchStatus) }}</el-tag>
          </div></el-col>
          <el-col :span="6"><div class="info-item"><span class="info-lbl">运输段数</span><span class="info-val">{{ (trackingData.tasks || []).length }}</span></div></el-col>
        </el-row>

        <el-table :data="trackingData.tasks || []" border stripe style="margin-bottom:16px">
          <el-table-column prop="taskNo" label="任务编号" width="150" />
          <el-table-column prop="plateNo" label="车牌号" width="120" />
          <el-table-column prop="driverName" label="司机" width="100" />
          <el-table-column label="发车时间" width="170"><template #default="{ row }">{{ fmt(row.actualDeparture) }}</template></el-table-column>
          <el-table-column label="到达时间" width="170"><template #default="{ row }">{{ fmt(row.actualArrival) }}</template></el-table-column>
          <el-table-column prop="status" label="状态" width="100">
            <template #default="{ row }"><el-tag :type="taskStatusType(row.status)" effect="light">{{ taskStatusText(row.status) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="质量指标" min-width="280">
            <template #default="{ row }">
              <span v-if="row.metric" class="metric-text">
                超温{{ row.metric.overTempDuration || 0 }}分钟 ·
                波动{{ row.metric.tempFluctuation || 0 }}℃ ·
                耗时{{ row.metric.transportDuration || 0 }}分钟 ·
                异常{{ row.metric.exceptionCount || 0 }}件 ·
                货损率{{ row.metric.damageRate || 0 }}%
              </span>
              <span v-else class="hint">未计算指标</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="card-title">节点时间线</div>
        <BatchTimeline :tasks="trackingData.tasks || []" />
      </div>

      <el-empty v-else description="请选择批次进行追踪" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Download } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { batchApi, trackingApi, exportApi } from '@/api/modules'
import BatchTimeline from '@/components/BatchTimeline.vue'

const batches = ref([])
const batchId = ref(null)
const trackingData = ref(null)
const loading = ref(false)

onMounted(async () => {
  const res = await batchApi.list()
  batches.value = res.data || []
})

async function load() {
  if (!batchId.value) { ElMessage.warning('请选择批次'); return }
  loading.value = true
  try {
    const res = await trackingApi.trackBatch(batchId.value)
    trackingData.value = res.data
    if (!res.data || !res.data.batchNo) ElMessage.info('未找到该批次的追踪信息')
  } finally { loading.value = false }
}

function fmt(t) { return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-' }

function statusType(s) {
  const m = { 'IN_STOCK': 'info', 'IN_TRANSIT': 'warning', 'DELIVERED': 'success', 'DAMAGED': 'danger' }
  return m[s] || 'info'
}
function statusText(s) {
  const m = { 'IN_STOCK': '在库', 'IN_TRANSIT': '运输中', 'DELIVERED': '已交付', 'DAMAGED': '已损毁' }
  return m[s] || s || '-'
}

function taskStatusType(s) {
  const m = { 'PENDING': 'info', 'IN_TRANSIT': 'warning', 'COMPLETED': 'success', 'EXCEPTION': 'danger' }
  return m[s] || 'info'
}
function taskStatusText(s) {
  const m = { 'PENDING': '待发车', 'IN_TRANSIT': '运输中', 'COMPLETED': '已完成', 'EXCEPTION': '异常' }
  return m[s] || s || '-'
}

async function onExport() {
  if (!batchId.value) { ElMessage.warning('请先选择批次'); return }
  try {
    const res = await exportApi.tracking(batchId.value)
    downloadFile(res, `批次追踪_${trackingData.value?.batchNo || batchId.value}.xlsx`)
    ElMessage.success('导出成功')
  } catch (e) { /* interceptor handles error */ }
}

function downloadFile(res, filename) {
  const blob = new Blob([res.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  window.URL.revokeObjectURL(url)
}
</script>

<style scoped>
.card-title { font-size: 15px; font-weight: 600; margin: 16px 0 12px; }
.info-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  background: var(--bg-page);
  border-radius: var(--radius);
  border: 1px solid var(--border);
}
.info-lbl { font-size: 12px; color: var(--text-secondary); }
.info-val { font-size: 15px; font-weight: 600; color: var(--text); }
.metric-text { font-size: 12px; color: var(--text-secondary); }
.hint { font-size: 12px; color: var(--text-placeholder); }
</style>
