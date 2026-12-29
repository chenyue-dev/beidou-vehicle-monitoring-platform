import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api } from '../api/client'
import type { Alarm, DashboardSummary, StreamStatus, Vehicle } from '../types'

export const useFleetStore = defineStore('fleet', () => {
  const vehicles = ref<Vehicle[]>([])
  const alarms = ref<Alarm[]>([])
  const summary = ref<DashboardSummary | null>(null)
  const loading = ref(false)
  const error = ref('')
  const lastUpdated = ref<Date | null>(null)
  const lastHeartbeat = ref<Date | null>(null)
  const connectionStatus = ref<StreamStatus>('connecting')

  const openAlarms = computed(() => alarms.value.filter((alarm) => alarm.status !== 'RESOLVED'))

  async function refresh(options: { silent?: boolean } = {}) {
    if (!options.silent) loading.value = true
    error.value = ''
    try {
      const [nextSummary, nextVehicles, nextAlarms] = await Promise.all([
        api.dashboard(),
        api.vehicles(),
        api.alarms(),
      ])
      summary.value = nextSummary
      vehicles.value = nextVehicles
      alarms.value = nextAlarms
      lastUpdated.value = new Date()
    } catch (exception) {
      error.value = exception instanceof Error ? exception.message : '数据加载失败'
    } finally {
      if (!options.silent) loading.value = false
    }
  }

  function mergeVehicle(vehicle: Vehicle) {
    const index = vehicles.value.findIndex((item) => item.id === vehicle.id)
    if (index >= 0) {
      vehicles.value[index] = vehicle
    } else {
      vehicles.value = [...vehicles.value, vehicle]
    }
    if (summary.value) {
      const onlineVehicles = vehicles.value.filter(
        (item) => item.status === 'ONLINE' || item.status === 'IDLE',
      ).length
      summary.value = {
        ...summary.value,
        totalVehicles: vehicles.value.length,
        onlineVehicles,
        onlineRate: Number(((onlineVehicles * 100) / Math.max(vehicles.value.length, 1)).toFixed(1)),
      }
    }
    lastUpdated.value = new Date()
  }

  function mergeAlarm(alarm: Alarm) {
    const existing = alarms.value.some((item) => item.id === alarm.id)
    if (existing) {
      alarms.value = alarms.value.map((item) => (item.id === alarm.id ? alarm : item))
    } else {
      alarms.value = [alarm, ...alarms.value].slice(0, 100)
    }
    if (summary.value && !existing && alarm.status !== 'RESOLVED') {
      summary.value = {
        ...summary.value,
        activeAlarms: summary.value.activeAlarms + 1,
        criticalAlarms:
          summary.value.criticalAlarms + (alarm.level === 'CRITICAL' ? 1 : 0),
      }
    }
    lastUpdated.value = new Date()
  }

  function setConnectionStatus(status: StreamStatus) {
    connectionStatus.value = status
  }

  function markHeartbeat() {
    lastHeartbeat.value = new Date()
    connectionStatus.value = 'connected'
  }

  async function acknowledge(id: string, note?: string) {
    const updated = await api.acknowledgeAlarm(id, note)
    alarms.value = alarms.value.map((alarm) => (alarm.id === id ? updated : alarm))
    await refresh()
  }

  async function resolve(id: string, note?: string) {
    const updated = await api.resolveAlarm(id, note)
    alarms.value = alarms.value.map((alarm) => (alarm.id === id ? updated : alarm))
    await refresh()
  }

  return {
    vehicles,
    alarms,
    summary,
    loading,
    error,
    lastUpdated,
    lastHeartbeat,
    connectionStatus,
    openAlarms,
    refresh,
    mergeVehicle,
    mergeAlarm,
    setConnectionStatus,
    markHeartbeat,
    acknowledge,
    resolve,
  }
})
