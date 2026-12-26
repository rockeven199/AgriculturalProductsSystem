<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="异常描述" clearable style="width:200px" @keyup.enter="load" />
        <el-select v-model="query.exceptionType" placeholder="异常类型" clearable style="width:140px" @change="load">
          <el-option label="超温" value="超温" />
          <el-option label="低温" value="低温" />
          <el-option label="湿度异常" value="湿度异常" />
          <el-option label="延误" value="延误" />
          <el-option label="破损" value="破损" />
        </el-select>
        <el-select v-model="query.severity" placeholder="严重度" clearable style="width:120px" @change="load">
          <el-option label="低" value="LOW" />
          <el-option label="中" value="MEDIUM" />
          <el-option label="高" value="HIGH" />
        </el-select>
        <el-select v-model="query.handled" placeholder="处理状态" clearable style="width:120px" @change="load">
          <el-option label="未处理" :value="0" />
          <el-option label="已处理" :value="1" />
        </el-select>
        <el-date-picker v-model="timeRange" type="datetimerange" range-separator="-" start-placeholder="开始" end-placeholder="结束" value-format="YYYY-MM-DD HH:mm:ss" style="width:360px" @change="onTimeChange" />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">登记异常</el-button>
      </div>
    </div>
    <el-alert v-if="!isAdmin" title="质量异常由系统管理员登记与处理，业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="exceptionType" label="类型" width="100">
          <template #default="{ row }"><el-tag :type="typeTag(row.exceptionType)" effect="light">{{ row.exceptionType }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="severity" label="严重度" width="100">
          <template #default="{ row }"><el-tag :type="sevType(row.severity)" effect="dark">{{ sevText(row.severity) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="occurredAt" label="发生时间" width="170" />
        <el-table-column label="任务ID" width="90"><template #default="{ row }">{{ row.taskId }}</template></el-table-column>
        <el-table-column label="批次ID" width="90"><template #default="{ row }">{{ row.batchId }}</template></el-table-column>
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
        <el-table-column label="处理状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.handled === 1 ? 'success' : 'warning'" effect="light">{{ row.handled === 1 ? '已处理' : '未处理' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.handled !== 1" text type="success" :icon="Check" @click="openHandle(row)">处理</el-button>
            <el-button v-if="isAdmin" text type="danger" :icon="Delete" @click="onDel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" v-model:page="query.pageNum" v-model:size="query.pageSize" @load="load" />
    </div>

    <el-dialog v-model="dialog.visible" :title="dialog.title" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="任务ID" prop="taskId"><el-input-number v-model="form.taskId" :min="1" style="width:100%" /></el-form-item>
        <el-form-item label="批次ID"><el-input-number v-model="form.batchId" :min="1" style="width:100%" /></el-form-item>
        <el-form-item label="异常类型" prop="exceptionType">
          <el-select v-model="form.exceptionType" style="width:100%">
            <el-option label="超温" value="超温" /><el-option label="低温" value="低温" />
            <el-option label="湿度异常" value="湿度异常" /><el-option label="延误" value="延误" /><el-option label="破损" value="破损" />
          </el-select>
        </el-form-item>
        <el-form-item label="严重度" prop="severity">
          <el-select v-model="form.severity" style="width:100%">
            <el-option label="低" value="LOW" /><el-option label="中" value="MEDIUM" /><el-option label="高" value="HIGH" />
          </el-select>
        </el-form-item>
        <el-form-item label="发生时间"><el-date-picker v-model="form.occurredAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" /></el-form-item>
        <el-form-item label="描述" prop="description"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="handleDialog.visible" title="处理异常" width="480px">
      <el-form label-width="100px">
        <el-form-item label="异常类型"><span>{{ handleDialog.row?.exceptionType }}</span></el-form-item>
        <el-form-item label="描述"><span>{{ handleDialog.row?.description }}</span></el-form-item>
        <el-form-item label="处理备注"><el-input v-model="handleDialog.remark" type="textarea" :rows="3" placeholder="填写处理措施" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onHandle">确认处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus, Edit, Delete, Check } from '@element-plus/icons-vue'
import { exceptionApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', exceptionType: '', severity: '', handled: null, startTime: '', endTime: '' })
const timeRange = ref([])
const dialog = reactive({ visible: false, title: '' })
const handleDialog = reactive({ visible: false, row: null, remark: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  taskId: [{ required: true, message: '请输入任务ID', trigger: 'blur' }],
  exceptionType: [{ required: true, message: '请选择异常类型', trigger: 'change' }],
  severity: [{ required: true, message: '请选择严重度', trigger: 'change' }],
  description: [{ required: true, message: '请输入描述', trigger: 'blur' }]
}

onMounted(load)

function onTimeChange(val) {
  if (val && val.length === 2) {
    query.startTime = val[0]; query.endTime = val[1]
  } else {
    query.startTime = ''; query.endTime = ''
  }
  load()
}

async function load() {
  loading.value = true
  try {
    const res = await exceptionApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() {
  query.keyword = ''; query.exceptionType = ''; query.severity = ''; query.handled = null
  query.startTime = ''; query.endTime = ''; query.pageNum = 1; timeRange.value = []
  load()
}

function typeTag(t) { const m = { '超温': 'danger', '低温': 'warning', '湿度异常': 'warning', '延误': 'info', '破损': 'info' }; return m[t] || 'info' }
function sevType(s) { const m = { 'LOW': 'info', 'MEDIUM': 'warning', 'HIGH': 'danger' }; return m[s] || 'info' }
function sevText(s) { const m = { 'LOW': '低', 'MEDIUM': '中', 'HIGH': '高' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, taskId: null, batchId: null, exceptionType: '', severity: 'MEDIUM', occurredAt: '', description: '', handled: 0, handleRemark: '' })
  dialog.title = '登记异常'; dialog.visible = true
}
function openEdit(row) { Object.assign(form, row); dialog.title = '编辑异常'; dialog.visible = true }
function openHandle(row) { handleDialog.row = row; handleDialog.remark = ''; handleDialog.visible = true }

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await exceptionApi.update(form) } else { await exceptionApi.add(form) }
      ElMessage.success('保存成功'); dialog.visible = false; load()
    } finally { saving.value = false }
  })
}

async function onHandle() {
  if (!handleDialog.remark) { ElMessage.warning('请填写处理备注'); return }
  saving.value = true
  try {
    await exceptionApi.handle(handleDialog.row.id, handleDialog.remark)
    ElMessage.success('已处理'); handleDialog.visible = false; load()
  } finally { saving.value = false }
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除该异常记录?', '提示', { type: 'warning' })
  await exceptionApi.remove(row.id); ElMessage.success('已删除'); load()
}
</script>
