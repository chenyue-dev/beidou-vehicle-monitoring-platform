<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import AlarmFeed from '../components/AlarmFeed.vue'
import { useFleetStore } from '../stores/fleet'

const fleet = useFleetStore()
const openCount = computed(() => fleet.alarms.filter((alarm) => alarm.status === 'OPEN').length)
const handlingCount = computed(() => fleet.alarms.filter((alarm) => alarm.status === 'ACKNOWLEDGED').length)
const resolvedCount = computed(() => fleet.alarms.filter((alarm) => alarm.status === 'RESOLVED').length)

async function resolve(id: string) {
  try {
    await fleet.resolve(id)
    ElMessage.success('处置完成，审计记录已生成')
  } catch (exception) {
    ElMessage.error(exception instanceof Error ? exception.message : '处置失败')
  }
}

onMounted(() => {
  if (!fleet.alarms.length) fleet.refresh()
})
</script>

<template>
  <div class="page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">ALARM OPERATIONS</div>
        <h1>告警处置中心</h1>
        <p>从感知到闭环，保留每一次人工处置与操作审计。</p>
      </div>
      <button class="ghost-button" @click="fleet.refresh()">刷新告警</button>
    </section>

    <section class="alarm-summary-grid">
      <div class="summary-strip critical"><span>待处置</span><strong>{{ openCount }}</strong><small>OPEN</small></div>
      <div class="summary-strip warning"><span>处理中</span><strong>{{ handlingCount }}</strong><small>IN PROGRESS</small></div>
      <div class="summary-strip success"><span>已闭环</span><strong>{{ resolvedCount }}</strong><small>RESOLVED</small></div>
    </section>

    <section class="panel alarm-table-panel">
      <div class="panel-heading">
        <div><span class="panel-index">01</span><strong>告警处置队列</strong></div>
        <span class="panel-meta">TENANT ISOLATED · AUDIT ENABLED</span>
      </div>
      <AlarmFeed :alarms="fleet.alarms" @resolve="resolve" />
    </section>
  </div>
</template>
