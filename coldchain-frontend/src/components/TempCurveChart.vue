<template>
  <v-chart v-if="option" :option="option" autoresize :style="{ height: height }" />
  <el-empty v-else :description="emptyText" :style="{ height: height }" />
</template>

<script setup>
import { computed } from 'vue'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent, MarkLineComponent, MarkAreaComponent } from 'echarts/components'
import VChart from 'vue-echarts'
import dayjs from 'dayjs'

use([CanvasRenderer, LineChart, GridComponent, TooltipComponent, LegendComponent, MarkLineComponent, MarkAreaComponent])

const props = defineProps({
  data: { type: Object, default: () => null },
  height: { type: String, default: '360px' },
  emptyText: { type: String, default: '请选择任务并加载数据' }
})

const option = computed(() => {
  const d = props.data
  if (!d || !d.points || d.points.length === 0) return null
  const times = d.points.map(p => dayjs(p.time).format('MM-DD HH:mm'))
  const temps = d.points.map(p => p.temperature)
  const hums = d.points.map(p => p.humidity)
  const outlierIdx = d.points.map((p, i) => p.outlier ? [i, p.temperature] : null).filter(Boolean)
  const markLines = []
  if (d.minThreshold != null) markLines.push({ yAxis: d.minThreshold, name: '下限', lineStyle: { color: '#67A33A', type: 'dashed' }, label: { formatter: '下限 ' + d.minThreshold + '℃' } })
  if (d.maxThreshold != null) markLines.push({ yAxis: d.maxThreshold, name: '上限', lineStyle: { color: '#C45A5A', type: 'dashed' }, label: { formatter: '上限 ' + d.maxThreshold + '℃' } })
  return {
    tooltip: { trigger: 'axis' },
    legend: { data: ['温度(℃)', '湿度(%)'], top: 0 },
    grid: { left: 50, right: 50, bottom: 50, top: 40 },
    xAxis: { type: 'category', data: times, axisLabel: { interval: Math.floor(times.length / 8) } },
    yAxis: [
      { type: 'value', name: '温度(℃)' },
      { type: 'value', name: '湿度(%)' }
    ],
    series: [
      {
        name: '温度(℃)',
        type: 'line',
        data: temps,
        smooth: false,
        symbol: 'none',
        itemStyle: { color: '#2E5C8A' },
        lineStyle: { width: 2 },
        markLine: { silent: true, symbol: 'none', data: markLines }
      },
      {
        name: '湿度(%)',
        type: 'line',
        yAxisIndex: 1,
        data: hums,
        smooth: false,
        symbol: 'none',
        itemStyle: { color: '#B0B7C3' },
        lineStyle: { width: 1, type: 'dotted' }
      },
      {
        name: '异常点',
        type: 'scatter',
        data: outlierIdx.map(([i, v]) => [i, v]),
        symbolSize: 8,
        itemStyle: { color: '#E6A23C' }
      }
    ],
    dataZoom: [{ type: 'inside' }, { type: 'slider', height: 18, bottom: 8 }]
  }
})
</script>
