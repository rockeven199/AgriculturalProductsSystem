<template>
  <div class="page-container">
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="批次号/产品名" clearable style="width:220px" @keyup.enter="load" />
        <el-select v-model="query.categoryId" placeholder="品类" clearable style="width:160px" @change="load">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width:120px" @change="load">
          <el-option label="在库" value="IN_STOCK" />
          <el-option label="运输中" value="IN_TRANSIT" />
          <el-option label="已交付" value="DELIVERED" />
          <el-option label="已损毁" value="DAMAGED" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增批次</el-button>
      </div>
    </div>

    <el-alert v-if="!isAdmin" title="农产品批次由系统管理员维护，业务操作员仅可查看。" type="info" :closable="false" show-icon style="margin-bottom:16px" />

    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="batchNo" label="批次号" width="150" />
        <el-table-column prop="productName" label="产品名称" min-width="120" />
        <el-table-column label="品类" width="110">
          <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="100">
          <template #default="{ row }">{{ row.quantity }} {{ row.unit }}</template>
        </el-table-column>
        <el-table-column prop="productionDate" label="生产日期" width="120" />
        <el-table-column prop="origin" label="产地" width="100" />
        <el-table-column prop="shelfLifeDays" label="保质期(天)" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status) }}</el-tag>
          </template>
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

    <el-dialog v-model="dialog.visible" :title="dialog.title" width="640px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="批次号" prop="batchNo"><el-input v-model="form.batchNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品名称" prop="productName"><el-input v-model="form.productName" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="品类" prop="categoryId">
            <el-select v-model="form.categoryId" placeholder="选择品类" style="width:100%">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="8"><el-form-item label="数量" prop="quantity"><el-input-number v-model="form.quantity" :min="0" :precision="2" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="单位" prop="unit">
            <el-select v-model="form.unit" style="width:100%">
              <el-option label="kg" value="kg" />
              <el-option label="箱" value="箱" />
              <el-option label="件" value="件" />
              <el-option label="吨" value="吨" />
              <el-option label="瓶" value="瓶" />
              <el-option label="筐" value="筐" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="生产日期" prop="productionDate"><el-date-picker v-model="form.productionDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产地"><el-input v-model="form.origin" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="保质期(天)"><el-input-number v-model="form.shelfLifeDays" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="状态">
            <el-select v-model="form.status" style="width:100%">
              <el-option label="在库" value="IN_STOCK" />
              <el-option label="运输中" value="IN_TRANSIT" />
              <el-option label="已交付" value="DELIVERED" />
              <el-option label="已损毁" value="DAMAGED" />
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
import { batchApi, categoryApi } from '@/api/modules'
import { getUser } from '@/utils/auth'
import Pagination from '@/components/Pagination.vue'

const user = getUser()
const isAdmin = computed(() => user?.role === 'ADMIN')
const categories = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', categoryId: null, status: '' })
const dialog = reactive({ visible: false, title: '' })
const formRef = ref()
const saving = ref(false)
const form = reactive({})
const rules = {
  batchNo: [{ required: true, message: '请输入批次号', trigger: 'blur' }],
  productName: [{ required: true, message: '请输入产品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择品类', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}

onMounted(async () => {
  const c = await categoryApi.list()
  categories.value = c.data || []
  await load()
})

async function load() {
  loading.value = true
  try {
    const res = await batchApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function reset() {
  query.keyword = ''; query.categoryId = null; query.status = ''
  query.pageNum = 1
  load()
}

function categoryName(id) {
  const c = categories.value.find(x => x.id === id)
  return c ? c.name : '-'
}

function statusType(s) {
  const m = { 'IN_STOCK': 'info', 'IN_TRANSIT': 'warning', 'DELIVERED': 'success', 'DAMAGED': 'danger' }
  return m[s] || 'info'
}
function statusText(s) { const m = { 'IN_STOCK': '在库', 'IN_TRANSIT': '运输中', 'DELIVERED': '已交付', 'DAMAGED': '已损毁' }; return m[s] || s }

function openAdd() {
  Object.assign(form, { id: null, batchNo: '', productName: '', categoryId: null, quantity: 0, unit: 'kg', productionDate: '', origin: '', shelfLifeDays: 0, status: 'IN_STOCK' })
  dialog.title = '新增批次'; dialog.visible = true
}

function openEdit(row) {
  Object.assign(form, row)
  dialog.title = '编辑批次'; dialog.visible = true
}

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (form.id) { await batchApi.update(form) } else { await batchApi.add(form) }
      ElMessage.success('保存成功')
      dialog.visible = false
      load()
    } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除批次 ' + row.batchNo + '?', '提示', { type: 'warning' })
  await batchApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}
</script>
