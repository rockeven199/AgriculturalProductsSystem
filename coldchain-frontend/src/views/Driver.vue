<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="姓名/电话" clearable style="width:220px" @keyup.enter="load" />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增司机</el-button>
      </div>
    </div>
    <el-alert v-if="!isAdmin" title="司机档案由系统管理员维护，业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe width="100%">
        <el-table-column prop="name" label="姓名" width="120" />
        <el-table-column prop="phone" label="电话" width="150" />
        <el-table-column prop="licenseNo" label="驾驶证号" width="180" />
        <el-table-column prop="licenseExpiry" label="证件到期日" width="130" />
        <el-table-column prop="status" label="状态" >
          <template #default="{ row }"><el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status)
              }}</el-tag></template>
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
    <el-dialog v-model="dialog.visible" :title="dialog.title" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="姓名" prop="name"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="电话" prop="phone"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="驾驶证号" prop="licenseNo"><el-input v-model="form.licenseNo" /></el-form-item>
        <el-form-item label="到期日"><el-date-picker v-model="form.licenseExpiry" type="date" value-format="YYYY-MM-DD"
            style="width:100%" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width:100%">
            <el-option label="可用" value="ACTIVE" />
            <el-option label="休假" value="ON_LEAVE" />
            <el-option label="离职" value="RESIGNED" />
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
import { driverApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const dialog = reactive({ visible: false, title: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入电话', trigger: 'blur' }]
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await driverApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() { query.keyword = ''; query.pageNum = 1; load() }
function statusType(s) { const m = { 'ACTIVE': 'success', 'ON_LEAVE': 'warning', 'RESIGNED': 'info' }; return m[s] || 'info' }
function statusText(s) { const m = { 'ACTIVE': '可用', 'ON_LEAVE': '休假', 'RESIGNED': '离职' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, name: '', phone: '', licenseNo: '', licenseExpiry: '', status: 'ACTIVE' })
  dialog.title = '新增司机'; dialog.visible = true
}
function openEdit(row) { Object.assign(form, row); dialog.title = '编辑司机'; dialog.visible = true }

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await driverApi.update(form) } else { await driverApi.add(form) }
      ElMessage.success('保存成功'); dialog.visible = false; load()
    } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除司机 ' + row.name + '?', '提示', { type: 'warning' })
  await driverApi.remove(row.id); ElMessage.success('已删除'); load()
}
</script>
