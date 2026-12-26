<template>
  <v-chart v-if="option" :option="option" autoresize :style="{ height: height }" />
  <el-empty v-else :description="emptyText" :style="{ height: height }" />
</template>

<script setup>
import { computed } from 'vue'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import VChart from 'vue-echarts'

use([CanvasRenderer, BarChart, GridComponent, TooltipComponent, LegendComponent])

const props = defineProps({
  data: { type: Array, default: () => [] },
  height: { type: String, default: '300px' },
  emptyText: { type: String, default: '暂无数据(请先执行指标计算)' }
})

const option = computed(() => {
  if (!props.data || props.data.length === 0) return null
  const plates = props.data.map(d => d.plateNo)
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: { data: ['超温时长(分钟)', '异常事件数', '货损率(%)'], top: 0 },
    grid: { left: 50, right: 40, bottom: 40, top: 40 },
    xAxis: { type: 'category', data: plates, axisLabel: { interval: 0, rotate: plates.length > 4 ? 30 : 0 } },
    yAxis: [
      { type: 'value', name: '数值' },
      { type: 'value', name: '货损率(%)', axisLabel: { formatter: '{value}%' } }
    ],
    series: [
      { name: '超温时长(分钟)', type: 'bar', data: props.data.map(d => d.overTempDuration || 0), itemStyle: { color: '#2E5C8A' } },
      { name: '异常事件数', type: 'bar', data: props.data.map(d => d.exceptionCount || 0), itemStyle: { color: '#67A33A' } },
      { name: '货损率(%)', type: 'bar', yAxisIndex: 1, data: props.data.map(d => d.damageRate || 0), itemStyle: { color: '#C45A5A' } }
    ]
  }
})
</script>
