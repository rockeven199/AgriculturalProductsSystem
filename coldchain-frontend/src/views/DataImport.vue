<template>
  <div class="page-container">
    <div class="page-title">数据导入与清洗</div>
    <el-alert v-if="!isAdmin" title="数据导入与清洗仅系统管理员可执行，业务操作员可查看传感器数据。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <el-row :gutter="16">
      <el-col :span="14">
        <div class="card">
          <div class="card-title">批量导入数据</div>
          <el-form label-width="100px">
            <el-form-item label="任务">
              <el-select v-model="importForm.taskId" filterable placeholder="选择任务" style="width:100%">
                <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="数据类型">
              <el-radio-group v-model="importForm.type">
                <el-radio-button value="sensor">温湿度数据</el-radio-button>
                <el-radio-button value="node">运输节点</el-radio-button>
                <el-radio-button value="damage">货损记录</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="JSON数据">
              <el-input v-model="importForm.jsonText" type="textarea" :rows="12" placeholder='粘贴 JSON 数组, 例如:[{"taskId":1,"recordedAt":"2026-10-10 10:00:00","temperature":3.5,"humidity":75}]' />
            </el-form-item>
            <el-form-item>
              <el-button v-if="isAdmin" type="primary" :loading="importing" @click="onImport">开始导入</el-button>
              <el-button @click="loadSample">载入示例</el-button>
              <el-button @click="importForm.jsonText = ''">清空</el-button>
            </el-form-item>
          </el-form>
          <el-alert v-if="importResult !== null" :title="importResult ? '导入成功: ' + importResult + ' 条' : '导入失败'" :type="importResult ? 'success' : 'error'" :closable="false" />
        </div>
      </el-col>
      <el-col :span="10">
        <div class="card">
          <div class="card-title">数据清洗</div>
          <el-alert title="清洗规则:时间对齐(1分钟间隔) → 去重(按时间) → 缺失插值(>2分钟空缺线性填充) → 异常值标记(越界>15℃或跳变>8℃)" type="info" :closable="false" show-icon style="margin-bottom:16px" />
          <el-form label-width="100px">
            <el-form-item label="任务">
              <el-select v-model="cleanseTaskId" filterable placeholder="选择任务" style="width:100%">
                <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button v-if="isAdmin" type="primary" :loading="cleansing" @click="onCleanse">执行清洗</el-button>
            </el-form-item>
          </el-form>
          <el-descriptions v-if="summary" :column="1" border style="margin-top:12px">
            <el-descriptions-item label="原始数据条数">{{ summary.rawCount }}</el-descriptions-item>
            <el-descriptions-item label="去重删除">{{ summary.duplicateRemoved }}</el-descriptions-item>
            <el-descriptions-item label="缺失填充">{{ summary.missingFilled }}</el-descriptions-item>
            <el-descriptions-item label="异常标记">{{ summary.outlierMarked }}</el-descriptions-item>
            <el-descriptions-item label="对齐后条数">{{ summary.alignedCount }}</el-descriptions-item>
          </el-descriptions>
        </div>
      </el-col>
    </el-row>

    <div class="card" style="margin-top:16px">
      <div class="card-title">传感器数据预览</div>
      <div class="toolbar-left" style="margin-bottom:12px">
        <el-select v-model="previewQuery.taskId" clearable placeholder="按任务筛选" style="width:180px" @change="loadPreview">
          <el-option v-for="t in tasks" :key="t.id" :label="t.taskNo" :value="t.id" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="loadPreview">查询</el-button>
      </div>
      <el-table :data="previewList" v-loading="previewLoading" border stripe size="small">
        <el-table-column prop="taskId" label="任务ID" width="90" />
        <el-table-column prop="recordedAt" label="时间" width="170" />
        <el-table-column prop="temperature" label="温度(℃)" width="110" />
        <el-table-column prop="humidity" label="湿度(%)" width="110" />
        <el-table-column label="异常" width="80"><template #default="{ row }"><el-tag v-if="row.isOutlier === 1" type="warning" size="small">异常</el-tag><span v-else>-</span></template></el-table-column>
        <el-table-column label="填充" width="80"><template #default="{ row }"><el-tag v-if="row.isMissingFilled === 1" type="info" size="small">填充</el-tag><span v-else>-</span></template></el-table-column>
        <el-table-column prop="dataQuality" label="质量" width="100">
          <template #default="{ row }">{{ qualityText(row.dataQuality) }}</template>
        </el-table-column>
      </el-table>
      <pagination :total="previewTotal" v-model:page="previewQuery.pageNum" v-model:size="previewQuery.pageSize" @load="loadPreview" />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { taskApi, dataApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const tasks = ref([])
const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const importForm = reactive({ taskId: null, type: 'sensor', jsonText: '' })
const importing = ref(false)
const importResult = ref(null)
const cleanseTaskId = ref(null)
const cleansing = ref(false)
const summary = ref(null)
const previewList = ref([])
const previewTotal = ref(0)
const previewLoading = ref(false)
const previewQuery = reactive({ pageNum: 1, pageSize: 10, taskId: null })

onMounted(async () => {
  const t = await taskApi.list()
  tasks.value = t.data || []
  await loadPreview()
})

async function onImport() {
  if (!importForm.taskId) { ElMessage.warning('请选择任务'); return }
  let data
  try { data = JSON.parse(importForm.jsonText) } catch (e) { ElMessage.error('JSON 格式错误: ' + e.message); return }
  if (!Array.isArray(data) || data.length === 0) { ElMessage.warning('请输入非空 JSON 数组'); return }
  // 为每条数据补 taskId(若未填)
  data = data.map(d => ({ ...d, taskId: d.taskId || importForm.taskId }))
  importing.value = true
  importResult.value = null
  try {
    let res
    if (importForm.type === 'sensor') res = await dataApi.importSensor(data)
    else if (importForm.type === 'node') res = await dataApi.importNode(data)
    else res = await dataApi.importDamage(data)
    importResult.value = res.data
    ElMessage.success('导入 ' + res.data + ' 条')
    loadPreview()
  } catch (e) {
    importResult.value = 0
    ElMessage.error(e.response?.data?.message || e.message || '导入失败')
  } finally { importing.value = false }
}

async function onCleanse() {
  if (!cleanseTaskId.value) { ElMessage.warning('请选择任务'); return }
  cleansing.value = true
  try {
    const res = await dataApi.cleansing(cleanseTaskId.value)
    summary.value = res.data
    ElMessage.success('清洗完成')
    loadPreview()
  } catch (e) {
    ElMessage.error(e.response?.data?.message || e.message || '清洗失败')
  } finally { cleansing.value = false }
}

async function loadPreview() {
  previewLoading.value = true
  try {
    const res = await dataApi.sensorPage(previewQuery)
    previewList.value = res.data.records
    previewTotal.value = res.data.total
  } finally { previewLoading.value = false }
}

function qualityText(q) {
  const m = { 'RAW': '原始', 'NORMAL': '正常', 'ALIGNED': '已对齐', 'CLEANSED': '已清洗', 'INTERPOLATED': '已插值', 'FILLED': '已填充' }
  return m[q] || q || '-'
}

function loadSample() {
  const tid = importForm.taskId || 1
  if (importForm.type === 'sensor') {
    importForm.jsonText = JSON.stringify([
      { taskId: tid, recordedAt: '2026-10-10 10:00:00', temperature: 3.5, humidity: 75 },
      { taskId: tid, recordedAt: '2026-10-10 10:01:00', temperature: 3.6, humidity: 76 },
      { taskId: tid, recordedAt: '2026-10-10 10:05:00', temperature: 9.2, humidity: 70 }
    ], null, 2)
  } else if (importForm.type === 'node') {
    importForm.jsonText = JSON.stringify([
      { taskId: tid, nodeName: '发货仓', nodeType: '起点', arrivedAt: '2026-10-10 09:00:00', departedAt: '2026-10-10 09:30:00', durationMin: 30, remark: '装车完成' }
    ], null, 2)
  } else {
    importForm.jsonText = JSON.stringify([
      { taskId: tid, damageType: '温度', damagedQty: 5.0, damageRate: 2.5, recordedAt: '2026-10-11 08:00:00', description: '部分叶菜萎蔫' }
    ], null, 2)
  }
}
</script>

<style scoped>
.card-title { font-size: 15px; font-weight: 600; margin-bottom: 16px; }
</style>
