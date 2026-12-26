<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="车牌号" clearable style="width:220px" @keyup.enter="load" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:120px" @change="load">
          <el-option label="空闲" value="ACTIVE" />
          <el-option label="运输中" value="IN_TRANSIT" />
          <el-option label="维修中" value="MAINTENANCE" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增车辆</el-button>
      </div>
    </div>
    <el-alert v-if="!isAdmin" title="车辆档案由系统管理员维护，业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />

    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="plateNo" label="车牌号" width="140" />
        <el-table-column prop="vehicleType" label="车辆类型" width="120" />
        <el-table-column prop="capacity" label="载重量(kg)" width="120" />
        <el-table-column label="冷链车" width="90">
          <template #default="{ row }">
            <el-tag :type="row.coldChainFlag === 1 ? 'success' : 'info'" effect="light">
              {{ row.coldChainFlag === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="gpsDeviceId" label="GPS设备ID" width="150" />
        <el-table-column prop="status" label="状态">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button text type="danger" :icon="Delete" @click="onDel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" v-model:page="query.pageNum" v-model:size="query.pageSize" @load="load" />
    </div>

    <el-dialog v-model="dialog.visible" :title="dialog.title" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="车牌号" prop="plateNo"><el-input v-model="form.plateNo" /></el-form-item>
        <el-form-item label="车辆类型" prop="vehicleType"><el-input v-model="form.vehicleType" /></el-form-item>
        <el-form-item label="载重量(kg)" prop="capacity"><el-input-number v-model="form.capacity" :min="0"
            style="width:100%" /></el-form-item>
        <el-form-item label="冷链车">
          <el-radio-group v-model="form.coldChainFlag">
            <el-radio :value="1">是</el-radio>
            <el-radio :value="0">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="GPS设备ID"><el-input v-model="form.gpsDeviceId" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width:100%">
            <el-option label="空闲" value="ACTIVE" />
            <el-option label="运输中" value="IN_TRANSIT" />
            <el-option label="维修中" value="MAINTENANCE" />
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
import { Search, Refresh, Plus, Edit, Delete } from '@element-plus/icons-vue'
import { vehicleApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const dialog = reactive({ visible: false, title: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  plateNo: [{ required: true, message: '请输入车牌号', trigger: 'blur' }],
  vehicleType: [{ required: true, message: '请输入车辆类型', trigger: 'blur' }]
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await vehicleApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() {
  query.keyword = ''; query.status = ''
  query.pageNum = 1
  load()
}

function statusType(s) {
  const m = { 'ACTIVE': 'success', 'IN_TRANSIT': 'warning', 'MAINTENANCE': 'danger' }
  return m[s] || 'info'
}
function statusText(s) { const m = { 'ACTIVE': '空闲', 'IN_TRANSIT': '运输中', 'MAINTENANCE': '维修中' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, plateNo: '', vehicleType: '', capacity: 0, coldChainFlag: 1, gpsDeviceId: '', status: 'ACTIVE' })
  dialog.title = '新增车辆'; dialog.visible = true
}

function openEdit(row) {
  Object.assign(form, row)
  dialog.title = '编辑车辆'; dialog.visible = true
}

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await vehicleApi.update(form) } else { await vehicleApi.add(form) }
      ElMessage.success('保存成功')
      dialog.visible = false
      load()
    } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除车辆 ' + row.plateNo + '?', '提示', { type: 'warning' })
  await vehicleApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
