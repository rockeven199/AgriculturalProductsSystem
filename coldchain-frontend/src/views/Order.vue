<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="订单号/发货人/收货人" clearable style="width:240px" @keyup.enter="load" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:120px" @change="load">
          <el-option label="待发车" value="PENDING" />
          <el-option label="运输中" value="IN_TRANSIT" />
          <el-option label="已完成" value="COMPLETED" />
          <el-option label="已取消" value="CANCELLED" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增订单</el-button>
      </div>
    </div>
    <el-alert v-if="!isAdmin" title="运输订单由系统管理员维护，业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="orderNo" label="订单号" width="150" />
        <el-table-column label="批次" width="140">
          <template #default="{ row }">{{ batchName(row.batchId) }}</template>
        </el-table-column>
        <el-table-column prop="shipper" label="发货人" width="100" />
        <el-table-column prop="consignee" label="收货人" width="100" />
        <el-table-column prop="originAddr" label="发货地" min-width="120" show-overflow-tooltip />
        <el-table-column prop="destAddr" label="目的地" min-width="120" show-overflow-tooltip />
        <el-table-column prop="expectedDeparture" label="预计发车" width="170" />
        <el-table-column prop="expectedArrival" label="预计到达" width="170" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="isAdmin" text type="danger" :icon="Delete" @click="onDel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" v-model:page="query.pageNum" v-model:size="query.pageSize" @load="load" />
    </div>
    <el-dialog v-model="dialog.visible" :title="dialog.title" width="680px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="订单号" prop="orderNo"><el-input v-model="form.orderNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="批次" prop="batchId">
            <el-select v-model="form.batchId" placeholder="选择批次" filterable style="width:100%">
              <el-option v-for="b in batches" :key="b.id" :label="b.batchNo + ' - ' + b.productName" :value="b.id" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="发货人" prop="shipper"><el-input v-model="form.shipper" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="收货人" prop="consignee"><el-input v-model="form.consignee" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="发货地"><el-input v-model="form.originAddr" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="目的地"><el-input v-model="form.destAddr" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="预计发车"><el-date-picker v-model="form.expectedDeparture" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="预计到达"><el-date-picker v-model="form.expectedArrival" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="状态">
            <el-select v-model="form.status" style="width:100%">
              <el-option label="待发车" value="PENDING" />
              <el-option label="运输中" value="IN_TRANSIT" />
              <el-option label="已完成" value="COMPLETED" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
          </el-form-item></el-col>
        </el-row>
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
import { Search, Refresh, Plus, Edit, Delete } from '@element-plus/icons-vue'
import { orderApi, batchApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const batches = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const dialog = reactive({ visible: false, title: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  orderNo: [{ required: true, message: '请输入订单号', trigger: 'blur' }],
  batchId: [{ required: true, message: '请选择批次', trigger: 'change' }],
  shipper: [{ required: true, message: '请输入发货人', trigger: 'blur' }],
  consignee: [{ required: true, message: '请输入收货人', trigger: 'blur' }]
}

onMounted(async () => {
  const b = await batchApi.list()
  batches.value = b.data || []
  await load()
})

async function load() {
  loading.value = true
  try {
    const res = await orderApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() { query.keyword = ''; query.status = ''; query.pageNum = 1; load() }
function batchName(id) { const b = batches.value.find(x => x.id === id); return b ? b.batchNo : '-' }
function statusType(s) { const m = { 'PENDING': 'info', 'IN_TRANSIT': 'warning', 'COMPLETED': 'success', 'CANCELLED': 'danger' }; return m[s] || 'info' }
function statusText(s) { const m = { 'PENDING': '待发车', 'IN_TRANSIT': '运输中', 'COMPLETED': '已完成', 'CANCELLED': '已取消' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, orderNo: '', batchId: null, shipper: '', consignee: '', originAddr: '', destAddr: '', expectedDeparture: '', expectedArrival: '', status: 'PENDING' })
  dialog.title = '新增订单'; dialog.visible = true
}
function openEdit(row) { Object.assign(form, row); dialog.title = '编辑订单'; dialog.visible = true }

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await orderApi.update(form) } else { await orderApi.add(form) }
      ElMessage.success('保存成功'); dialog.visible = false; load()
    } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除订单 ' + row.orderNo + '?', '提示', { type: 'warning' })
  await orderApi.remove(row.id); ElMessage.success('已删除'); load()
}
</script>
