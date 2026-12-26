<template>
  <v-chart v-if="option" :option="option" autoresize :style="{ height: height }" />
  <el-empty v-else :description="emptyText" :style="{ height: height }" />
</template>

<script setup>
import { computed } from 'vue'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'

use([CanvasRenderer, BarChart, GridComponent, TooltipComponent])

const props = defineProps({
  data: { type: Array, default: () => [] },
  height: { type: String, default: '300px' },
  emptyText: { type: String, default: '暂无货损数据' }
})

const option = computed(() => {
  if (!props.data || props.data.length === 0) return null
  const labels = props.data.map(d => d.batchNo)
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params) => {
        const idx = params[0].dataIndex
        const d = props.data[idx]
        return `${d.batchNo} ${d.productName}<br/>货损数量: ${d.damagedQty}<br/>货损率: ${d.damageRate}%`
      }
    },
    grid: { left: 50, right: 30, bottom: 50, top: 20 },
    xAxis: { type: 'category', data: labels, axisLabel: { interval: 0, rotate: labels.length > 3 ? 25 : 0 } },
    yAxis: { type: 'value', name: '货损率(%)', axisLabel: { formatter: '{value}%' } },
    series: [{
      type: 'bar',
      data: props.data.map(d => d.damageRate || 0),
      itemStyle: { color: '#C45A5A', borderRadius: [4, 4, 0, 0] },
      label: { show: true, position: 'top', formatter: '{c}%' }
    }]
  }
})
</script>
