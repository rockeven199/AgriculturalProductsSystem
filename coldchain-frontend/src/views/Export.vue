<template>
  <div class="page-container">
    <div class="page-title">结果导出</div>

    <el-row :gutter="16">
      <el-col :span="8">
        <div class="card export-card">
          <div class="card-title">运输质量指标导出</div>
          <el-icon :size="36" color="var(--primary)"><TrendCharts /></el-icon>
          <div class="card-desc">导出全部运输任务的质量指标（超温时长、温度波动、运输耗时、异常数、货损率等）</div>
          <el-button type="primary" :icon="Download" :loading="exporting.metric" @click="onExport('metric')">导出 Excel</el-button>
        </div>
      </el-col>

      <el-col :span="8">
        <div class="card export-card">
          <div class="card-title">质量异常事件导出</div>
          <el-icon :size="36" color="var(--primary)"><Warning /></el-icon>
          <div class="card-desc">导出全部质量异常记录（异常类型、严重度、发生时间、处理状态等）</div>
          <el-button type="primary" :icon="Download" :loading="exporting.exception" @click="onExport('exception')">导出 Excel</el-button>
        </div>
      </el-col>

      <el-col :span="8">
        <div class="card export-card">
          <div class="card-title">批次追踪结果导出</div>
          <el-icon :size="36" color="var(--primary)"><Position /></el-icon>
          <div class="card-desc">导出指定批次的完整追踪链路（任务、节点、指标汇总）</div>
          <el-select v-model="batchId" filterable placeholder="选择批次" style="width:100%;margin-bottom:12px">
            <el-option v-for="b in batches" :key="b.id" :label="b.batchNo + ' - ' + b.productName" :value="b.id" />
          </el-select>
          <el-button type="primary" :icon="Download" :loading="exporting.tracking" @click="onExport('tracking')">导出 Excel</el-button>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, TrendCharts, Warning, Position } from '@element-plus/icons-vue'
import { batchApi, exportApi } from '@/api/modules'

const batches = ref([])
const batchId = ref(null)
const exporting = reactive({ metric: false, exception: false, tracking: false })

onMounted(async () => {
  const res = await batchApi.list()
  batches.value = res.data || []
})

async function onExport(type) {
  if (type === 'tracking' && !batchId.value) { ElMessage.warning('请选择批次'); return }
  exporting[type] = true
  try {
    let res
    if (type === 'metric') {
      res = await exportApi.metric()
      downloadFile(res, '运输质量指标.xlsx')
    } else if (type === 'exception') {
      res = await exportApi.exception()
      downloadFile(res, '质量异常事件.xlsx')
    } else if (type === 'tracking') {
      res = await exportApi.tracking(batchId.value)
      const b = batches.value.find(x => x.id === batchId.value)
      downloadFile(res, `批次追踪_${b?.batchNo || batchId.value}.xlsx`)
    }
    ElMessage.success('导出成功')
  } catch (e) { /* interceptor handles error */ }
  finally { exporting[type] = false }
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
.export-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 24px 16px;
  gap: 12px;
  height: 100%;
}
.card-title { font-size: 15px; font-weight: 600; }
.card-desc {
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.6;
  flex: 1;
}
</style>
