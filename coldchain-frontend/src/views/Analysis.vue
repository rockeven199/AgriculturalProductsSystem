<template>
  <div class="page-container">
    <div class="page-title">指标分析与可视化</div>
    <el-tabs v-model="activeTab">
      <el-tab-pane label="指标计算" name="metric">
        <div class="card">
          <div class="card-title">运输质量指标计算</div>
          <div class="toolbar-left" style="margin-bottom:16px">
            <el-select v-model="metricTaskId" filterable placeholder="选择运输任务" style="width:240px">
              <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
            </el-select>
            <el-button v-if="isAdmin" type="primary" :loading="calcLoading" @click="onCalc">计算指标</el-button>
            <el-button @click="loadMetric">查询指标</el-button>
          </div>
          <el-alert v-if="!isAdmin" title="指标计算仅系统管理员可执行，业务操作员可查询已有结果。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
          <el-row :gutter="16" v-if="metric">
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ metric.overTempDuration || 0 }}</div><div class="metric-lbl">超温时长(分钟)</div></div></el-col>
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ metric.tempFluctuation || 0 }}</div><div class="metric-lbl">温度波动(℃)</div></div></el-col>
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ metric.transportDuration || 0 }}</div><div class="metric-lbl">运输耗时(分钟)</div></div></el-col>
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ metric.exceptionCount || 0 }}</div><div class="metric-lbl">异常事件数</div></div></el-col>
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ metric.damageRate || 0 }}%</div><div class="metric-lbl">货损率</div></div></el-col>
            <el-col :span="4"><div class="metric-card"><div class="metric-val">{{ fmt(metric.calculatedAt) }}</div><div class="metric-lbl">计算时间</div></div></el-col>
          </el-row>
          <el-empty v-else description="请选择任务并计算指标" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="温度曲线" name="curve">
        <div class="card">
          <div class="card-title">运输批次温度变化曲线</div>
          <div class="toolbar-left" style="margin-bottom:16px">
            <el-select v-model="curveTaskId" filterable placeholder="选择运输任务" style="width:240px" @change="loadCurve">
              <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
            </el-select>
            <el-button type="primary" @click="loadCurve">加载曲线</el-button>
          </div>
          <div v-if="curveData" class="curve-info">
            <el-tag>批次: {{ curveData.batchNo }}</el-tag>
            <el-tag type="success">产品: {{ curveData.productName }}</el-tag>
            <el-tag type="warning">温度区间: {{ curveData.minThreshold }}℃ ~ {{ curveData.maxThreshold }}℃</el-tag>
          </div>
          <TempCurveChart :data="curveData" height="380px" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="车辆异常对比" name="vehicle">
        <div class="card">
          <div class="card-title">不同车辆运输异常对比</div>
          <div class="toolbar-left" style="margin-bottom:12px">
            <el-button type="primary" @click="loadVehicleCompare">刷新数据</el-button>
            <span class="hint">需先对相关任务执行指标计算</span>
          </div>
          <VehicleCompareChart :data="vehicleData" height="360px" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="批次货损统计" name="batch">
        <div class="card">
          <div class="card-title">不同农产品批次货损统计</div>
          <div class="toolbar-left" style="margin-bottom:12px">
            <el-button type="primary" @click="loadBatchDamage">刷新数据</el-button>
          </div>
          <BatchDamageChart :data="batchData" height="360px" />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { taskApi, metricApi, analysisApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import TempCurveChart from '@/components/TempCurveChart.vue'
import VehicleCompareChart from '@/components/VehicleCompareChart.vue'
import BatchDamageChart from '@/components/BatchDamageChart.vue'

const tasks = ref([])
const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const activeTab = ref('metric')
const metricTaskId = ref(null)
const metric = ref(null)
const calcLoading = ref(false)
const curveTaskId = ref(null)
const curveData = ref(null)
const vehicleData = ref([])
const batchData = ref([])

onMounted(async () => {
  const t = await taskApi.list()
  tasks.value = t.data || []
  loadVehicleCompare()
  loadBatchDamage()
})

function fmt(t) { return t ? dayjs(t).format('MM-DD HH:mm') : '-' }

async function onCalc() {
  if (!metricTaskId.value) { ElMessage.warning('请选择任务'); return }
  calcLoading.value = true
  try {
    const res = await metricApi.calc(metricTaskId.value)
    metric.value = res.data
    ElMessage.success('计算完成')
  } finally { calcLoading.value = false }
}

async function loadMetric() {
  if (!metricTaskId.value) { ElMessage.warning('请选择任务'); return }
  const res = await metricApi.get(metricTaskId.value)
  metric.value = res.data
  if (!res.data) ElMessage.info('该任务尚未计算指标')
}

async function loadCurve() {
  if (!curveTaskId.value) { ElMessage.warning('请选择任务'); return }
  const res = await analysisApi.tempCurve(curveTaskId.value)
  curveData.value = res.data
}

async function loadVehicleCompare() {
  try {
    const res = await analysisApi.vehicleCompare()
    vehicleData.value = res.data || []
  } catch (e) { /* ignore */ }
}

async function loadBatchDamage() {
  try {
    const res = await analysisApi.batchDamage()
    batchData.value = res.data || []
  } catch (e) { /* ignore */ }
}
</script>

<style scoped>
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 16px; }
.metric-card {
  background: var(--bg-page);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 16px 8px;
  text-align: center;
}
.metric-val { font-size: 22px; font-weight: 600; color: var(--primary); }
.metric-lbl { font-size: 12px; color: var(--text-secondary); margin-top: 6px; }
.curve-info { display: flex; gap: 12px; margin-bottom: 12px; }
.hint { color: var(--text-placeholder); font-size: 12px; }
</style>
