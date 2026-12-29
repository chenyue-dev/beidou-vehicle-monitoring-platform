<script setup lang="ts">
import type { Alarm } from '../types'

defineProps<{
  alarms: Alarm[]
  compact?: boolean
}>()

const emit = defineEmits<{
  acknowledge: [id: string]
  resolve: [id: string]
}>()

const labels: Record<string, string> = {
  SPEEDING: '超速',
  GEOFENCE: '围栏',
  FATIGUE: '疲劳驾驶',
  DEVICE_OFFLINE: '设备离线',
  PARKING_TIMEOUT: '异常停车',
  EMERGENCY_SOS: '紧急报警 / SOS',
  DANGER_WARNING: '危险预警',
  DEVICE_FAULT: '设备故障',
  ROUTE_DEVIATION: '路线偏离',
}

const levelLabels: Record<string, string> = {
  CRITICAL: '紧急',
  HIGH: '高',
  MEDIUM: '中',
  LOW: '低',
}

const statusLabels: Record<string, string> = {
  OPEN: '待处置',
  ACKNOWLEDGED: '处理中',
  RESOLVED: '已关闭',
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
          <span class="alarm-meta-main">
            <span class="alarm-type">{{ labels[alarm.type] ?? alarm.type }}</span>
            <span class="alarm-level-tag">{{ levelLabels[alarm.level] ?? alarm.level }}</span>
          </span>
          <span>
            {{ alarm.source === 'TERMINAL_REPORT' ? '终端上报' : '平台规则' }}
            · {{ timeOf(alarm.occurredAt) }}
          </span>
        </div>
        <strong>{{ alarm.vehiclePlate }} · {{ alarm.vehicleName }}</strong>
        <p>{{ alarm.summary }}</p>
        <p v-if="!compact && alarm.handlingNote" class="alarm-note">
          处理备注：{{ alarm.handlingNote }}
        </p>
        <div v-if="!compact" class="alarm-actions">
          <span class="status-tag">
            {{ statusLabels[alarm.status] ?? alarm.status }}
            <template v-if="alarm.assignee"> · {{ alarm.assignee }}</template>
          </span>
          <div class="alarm-action-buttons">
            <el-button
              v-if="alarm.status === 'OPEN'"
              size="small"
              text
              type="primary"
              @click="emit('acknowledge', alarm.id)"
            >
              确认处理
            </el-button>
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
      </div>
    </article>
  </div>
</template>
