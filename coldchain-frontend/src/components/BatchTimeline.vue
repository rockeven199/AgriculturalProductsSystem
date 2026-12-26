<template>
  <div class="timeline-wrapper">
    <el-timeline v-if="items.length">
      <el-timeline-item
        v-for="(it, i) in items"
        :key="i"
        :timestamp="it.time"
        placement="top"
        :type="it.type"
      >
        <div class="tl-card">
          <div class="tl-title">{{ it.title }}</div>
          <div class="tl-desc" v-if="it.desc">{{ it.desc }}</div>
        </div>
      </el-timeline-item>
    </el-timeline>
    <el-empty v-else description="暂无节点记录" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import dayjs from 'dayjs'

const props = defineProps({
  tasks: { type: Array, default: () => [] }
})

const items = computed(() => {
  const list = []
  for (const t of props.tasks) {
    if (t.actualDeparture) {
      list.push({ time: fmt(t.actualDeparture), title: '任务 ' + (t.taskNo || '') + ' 发车', desc: '车牌 ' + (t.plateNo || '-') + ' · 司机 ' + (t.driverName || '-'), type: 'primary' })
    }
    for (const n of (t.nodes || [])) {
      list.push({
        time: fmt(n.arrivedAt),
        title: (n.nodeName || '节点') + ' · ' + (n.nodeType || ''),
        desc: '到达 ' + fmt(n.arrivedAt) + ' · 离开 ' + fmt(n.departedAt) + ' · 停留 ' + (n.durationMin || 0) + '分钟' + (n.remark ? ' · ' + n.remark : ''),
        type: n.remark && n.remark.includes('延误') ? 'warning' : 'info'
      })
    }
    if (t.actualArrival) {
      list.push({ time: fmt(t.actualArrival), title: '任务 ' + (t.taskNo || '') + ' 到达终点', desc: metricText(t.metric), type: 'success' })
    }
  }
  return list.sort((a, b) => (a.time || '').localeCompare(b.time || ''))
})

function fmt(t) {
  return t ? dayjs(t).format('YYYY-MM-DD HH:mm') : '-'
}

function metricText(m) {
  if (!m) return ''
  return `超温${m.overTempDuration || 0}分钟 · 波动${m.tempFluctuation || 0}℃ · 耗时${m.transportDuration || 0}分钟 · 异常${m.exceptionCount || 0}件 · 货损率${m.damageRate || 0}%`
}
</script>

<style scoped>
.timeline-wrapper {
  padding: 8px 0;
}
.tl-card {
  padding: 8px 12px;
  background: var(--bg-page);
  border-radius: 6px;
  border: 1px solid var(--border);
}
.tl-title {
  font-weight: 600;
  color: var(--text);
  margin-bottom: 4px;
}
.tl-desc {
  font-size: 12px;
  color: var(--text-secondary);
  line-height: 1.6;
}
</style>
