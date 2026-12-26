<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="任务编号" clearable style="width:200px" @keyup.enter="load" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:120px" @change="load">
          <el-option label="待发车" value="PENDING" />
          <el-option label="运输中" value="IN_TRANSIT" />
          <el-option label="已完成" value="COMPLETED" />
          <el-option label="异常" value="EXCEPTION" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增任务</el-button>
      </div>
    </div>
    <el-alert v-if="!isAdmin" title="运输任务由系统管理员维护（含发车、到达），业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="taskNo" label="任务编号" width="150" />
        <el-table-column label="订单号" width="150"><template #default="{ row }">{{ orderName(row.orderId) }}</template></el-table-column>
        <el-table-column label="车辆" width="120"><template #default="{ row }">{{ plateName(row.vehicleId) }}</template></el-table-column>
        <el-table-column label="司机" width="100"><template #default="{ row }">{{ driverName(row.driverId) }}</template></el-table-column>
        <el-table-column prop="actualDeparture" label="实际发车" width="170" />
        <el-table-column prop="actualArrival" label="实际到达" width="170" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="340" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" text type="success" :icon="Van" @click="onDepart(row)">发车</el-button>
            <el-button v-if="row.status === 'IN_TRANSIT'" text type="primary" :icon="CircleCheck" @click="onArrive(row)">到达</el-button>
            <el-button text type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="isAdmin" text type="danger" :icon="Delete" @click="onDel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" v-model:page="query.pageNum" v-model:size="query.pageSize" @load="load" />
    </div>
    <el-dialog v-model="dialog.visible" :title="dialog.title" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="任务编号" prop="taskNo"><el-input v-model="form.taskNo" /></el-form-item>
        <el-form-item label="订单" prop="orderId">
          <el-select v-model="form.orderId" placeholder="选择订单" filterable style="width:100%">
            <el-option v-for="o in orders" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="车辆" prop="vehicleId">
          <el-select v-model="form.vehicleId" placeholder="选择车辆" filterable style="width:100%">
            <el-option v-for="v in vehicles" :key="v.id" :label="v.plateNo" :value="v.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="司机" prop="driverId">
          <el-select v-model="form.driverId" placeholder="选择司机" filterable style="width:100%">
            <el-option v-for="d in drivers" :key="d.id" :label="d.name" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="实际发车"><el-date-picker v-model="form.actualDeparture" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" /></el-form-item>
        <el-form-item label="实际到达"><el-date-picker v-model="form.actualArrival" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width:100%">
            <el-option label="待发车" value="PENDING" />
            <el-option label="运输中" value="IN_TRANSIT" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="异常" value="EXCEPTION" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus, Edit, Delete, Van, CircleCheck } from '@element-plus/icons-vue'
import { taskApi, orderApi, vehicleApi, driverApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const orders = ref([])
const vehicles = ref([])
const drivers = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const dialog = reactive({ visible: false, title: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  taskNo: [{ required: true, message: '请输入任务编号', trigger: 'blur' }],
  orderId: [{ required: true, message: '请选择订单', trigger: 'change' }],
  vehicleId: [{ required: true, message: '请选择车辆', trigger: 'change' }],
  driverId: [{ required: true, message: '请选择司机', trigger: 'change' }]
}

onMounted(async () => {
  const [o, v, d] = await Promise.all([orderApi.list(), vehicleApi.list(), driverApi.list()])
  orders.value = o.data || []; vehicles.value = v.data || []; drivers.value = d.data || []
  await load()
})

async function load() {
  loading.value = true
  try {
    const res = await taskApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() { query.keyword = ''; query.status = ''; query.pageNum = 1; load() }
function orderName(id) { const o = orders.value.find(x => x.id === id); return o ? o.orderNo : '-' }
function plateName(id) { const v = vehicles.value.find(x => x.id === id); return v ? v.plateNo : '-' }
function driverName(id) { const d = drivers.value.find(x => x.id === id); return d ? d.name : '-' }
function statusType(s) { const m = { 'PENDING': 'info', 'IN_TRANSIT': 'warning', 'COMPLETED': 'success', 'EXCEPTION': 'danger' }; return m[s] || 'info' }
function statusText(s) { const m = { 'PENDING': '待发车', 'IN_TRANSIT': '运输中', 'COMPLETED': '已完成', 'EXCEPTION': '异常' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, taskNo: '', orderId: null, vehicleId: null, driverId: null, actualDeparture: '', actualArrival: '', status: 'PENDING' })
  dialog.title = '新增任务'; dialog.visible = true
}
function openEdit(row) { Object.assign(form, row); dialog.title = '编辑任务'; dialog.visible = true }

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await taskApi.update(form) } else { await taskApi.add(form) }
      ElMessage.success('保存成功'); dialog.visible = false; load()
    } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除任务 ' + row.taskNo + '?', '提示', { type: 'warning' })
  await taskApi.remove(row.id); ElMessage.success('已删除'); load()
}

async function onDepart(row) {
  await ElMessageBox.confirm('确认发车? 任务: ' + row.taskNo, '提示', { type: 'warning' })
  const now = new Date()
  const ts = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0') + '-' + String(now.getDate()).padStart(2, '0') + ' ' + String(now.getHours()).padStart(2, '0') + ':' + String(now.getMinutes()).padStart(2, '0') + ':' + String(now.getSeconds()).padStart(2, '0')
  await taskApi.update({ ...row, status: 'IN_TRANSIT', actualDeparture: ts })
  ElMessage.success('已发车'); load()
}

async function onArrive(row) {
  await ElMessageBox.confirm('确认到达? 任务: ' + row.taskNo, '提示', { type: 'warning' })
  const now = new Date()
  const ts = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0') + '-' + String(now.getDate()).padStart(2, '0') + ' ' + String(now.getHours()).padStart(2, '0') + ':' + String(now.getMinutes()).padStart(2, '0') + ':' + String(now.getSeconds()).padStart(2, '0')
  await taskApi.update({ ...row, status: 'COMPLETED', actualArrival: ts })
  ElMessage.success('已到达'); load()
}
</script>
