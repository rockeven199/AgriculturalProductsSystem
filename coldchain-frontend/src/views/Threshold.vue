<template>
  <div class="page-container">
    <div class="page-title">温度阈值配置</div>
    <el-alert title="边界约束:温度阈值由系统管理员根据不同农产品的实际要求配置,业务操作员仅可查看,影响超温时长等指标计算。" type="info" :closable="false" show-icon style="margin-bottom:16px" />
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="query.keyword" placeholder="品类名称" clearable style="width:220px" @keyup.enter="load" />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
      </div>
      <div class="toolbar-right">
        <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openAdd">新增品类</el-button>
      </div>
    </div>
    <div class="card">
      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="name" label="品类名称" width="160" />
        <el-table-column prop="minTemp" label="最低温度(℃)" width="130">
          <template #default="{ row }"><span :style="{color: '#67A33A'}">{{ row.minTemp }}</span></template>
        </el-table-column>
        <el-table-column prop="maxTemp" label="最高温度(℃)" width="130">
          <template #default="{ row }"><span :style="{color: '#C45A5A'}">{{ row.maxTemp }}</span></template>
        </el-table-column>
        <el-table-column prop="humidityMin" label="最低湿度(%)" width="130" />
        <el-table-column prop="humidityMax" label="最高湿度(%)" width="130" />
        <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
        <el-table-column v-if="isAdmin" label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-if="isAdmin" text type="primary" :icon="Edit" @click="openEdit(row)">配置</el-button>
            <el-button v-if="isAdmin" text type="danger" :icon="Delete" @click="onDel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" v-model:page="query.pageNum" v-model:size="query.pageSize" @load="load" />
    </div>
    <el-dialog v-model="dialog.visible" :title="dialog.title" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="品类名称" prop="name"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="最低温度(℃)" prop="minTemp"><el-input-number v-model="form.minTemp" :precision="1" :step="0.5" style="width:100%" /></el-form-item>
        <el-form-item label="最高温度(℃)" prop="maxTemp"><el-input-number v-model="form.maxTemp" :precision="1" :step="0.5" style="width:100%" /></el-form-item>
        <el-form-item label="最低湿度(%)"><el-input-number v-model="form.humidityMin" :precision="1" :step="1" style="width:100%" /></el-form-item>
        <el-form-item label="最高湿度(%)"><el-input-number v-model="form.humidityMax" :precision="1" :step="1" style="width:100%" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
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
import { Search, Plus, Edit, Delete } from '@element-plus/icons-vue'
import { categoryApi } from '@/api/modules'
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
  name: [{ required: true, message: '请输入品类名称', trigger: 'blur' }],
  minTemp: [{ required: true, message: '请输入最低温度', trigger: 'blur' }],
  maxTemp: [{ required: true, message: '请输入最高温度', trigger: 'blur' }]
}

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await categoryApi.page(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally { loading.value = false }
}

function openAdd() {
  Object.assign(form, { id: null, name: '', minTemp: 0, maxTemp: 4, humidityMin: 60, humidityMax: 90, description: '' })
  dialog.title = '新增品类'; dialog.visible = true
}
function openEdit(row) { Object.assign(form, row); dialog.title = '编辑品类阈值'; dialog.visible = true }

async function onSave() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    if (form.minTemp >= form.maxTemp) { ElMessage.warning('最低温度须小于最高温度'); return }
    saving.value = true
    try {
      if (form.id) { await categoryApi.update(form) } else { await categoryApi.add(form) }
      ElMessage.success('保存成功'); dialog.visible = false; load()
    } catch (e) { /* 403 由拦截器提示 */ } finally { saving.value = false }
  })
}

async function onDel(row) {
  await ElMessageBox.confirm('确认删除品类 ' + row.name + '?', '提示', { type: 'warning' })
  await categoryApi.remove(row.id); ElMessage.success('已删除'); load()
}
</script>
