<script setup lang="ts">
import type { Alarm } from '../types'

defineProps<{
  alarms: Alarm[]
  compact?: boolean
}>()

const emit = defineEmits<{
  resolve: [id: string]
}>()

const labels: Record<string, string> = {
  SPEEDING: '超速',
  GEOFENCE: '围栏',
  FATIGUE: '疲劳驾驶',
  DEVICE_OFFLINE: '设备离线',
  PARKING_TIMEOUT: '异常停车',
}

function timeOf(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(value))
}
</script>

<template>
  <div class="alarm-feed" :class="{ compact }">
    <div v-if="alarms.length === 0" class="empty-state">暂时没有活动告警</div>
    <article
      v-for="alarm in alarms"
      :key="alarm.id"
      class="alarm-item"
      :class="[`level-${alarm.level.toLowerCase()}`, `state-${alarm.status.toLowerCase()}`]"
    >
      <div class="alarm-rail"></div>
      <div class="alarm-content">
        <div class="alarm-meta">
          <span class="alarm-type">{{ labels[alarm.type] ?? alarm.type }}</span>
          <span>{{ timeOf(alarm.occurredAt) }}</span>
        </div>
        <strong>{{ alarm.vehiclePlate }} · {{ alarm.vehicleName }}</strong>
        <p>{{ alarm.summary }}</p>
        <div v-if="!compact" class="alarm-actions">
          <span class="status-tag">{{ alarm.status === 'OPEN' ? '待处置' : alarm.status === 'ACKNOWLEDGED' ? '处理中' : '已关闭' }}</span>
          <el-button
            v-if="alarm.status !== 'RESOLVED'"
            size="small"
            text
            type="primary"
            @click="emit('resolve', alarm.id)"
          >
            完成处置
          </el-button>
        </div>
      </div>
    </article>
  </div>
</template>
