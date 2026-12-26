<template>
  <div class="pagination-wrapper">
    <el-pagination
      background
      layout="total, sizes, prev, pager, next, jumper"
      :total="total"
      :current-page="page"
      :page-size="size"
      :page-sizes="[10, 20, 50, 100]"
      @current-change="onPage"
      @size-change="onSize"
    />
  </div>
</template>

<script setup>
const props = defineProps({
  total: { type: Number, default: 0 }
})
const page = defineModel('page', { type: Number, default: 1 })
const size = defineModel('size', { type: Number, default: 10 })
const emit = defineEmits(['load'])

function onPage(p) { page.value = p; emit('load') }
function onSize(s) { size.value = s; page.value = 1; emit('load') }
</script>

<style scoped>
.pagination-wrapper {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
