<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/client'
import { isDemoMode } from '../config'
import { useFleetStore } from '../stores/fleet'
import type { Alarm, FleetStream, Vehicle } from '../types'
import AlarmFeed from '../components/AlarmFeed.vue'
import MetricCard from '../components/MetricCard.vue'

const CommandMap = defineAsyncComponent(() => import('../components/CommandMap.vue'))
const TrendChart = defineAsyncComponent(() => import('../components/TrendChart.vue'))

const fleet = useFleetStore()
const selectedId = ref<string | null>(null)
const tickLoading = ref(false)
let pollTimer = 0
let reconcileTimer = 0
let stream: FleetStream | null = null

const trend = computed(() => fleet.summary?.alarmTrend ?? [])
const activeAlarms = computed(() => fleet.openAlarms.slice(0, 4))
const selected = computed(
  () => fleet.vehicles.find((vehicle) => vehicle.id === selectedId.value) ?? null,
)
const connectionLabel = computed(() => {
  if (fleet.connectionStatus === 'connected') {
    return isDemoMode ? '演示实时已连接' : 'SSE 实时已连接'
  }
  if (fleet.connectionStatus === 'reconnecting') return 'SSE 重连中 · 轮询兜底'
  return '正在建立实时连接'
})
const lastUpdated = computed(() =>
  fleet.lastUpdated
    ? new Intl.DateTimeFormat('zh-CN', {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        hour12: false,
      }).format(fleet.lastUpdated)
    : '--:--:--',
)

const distribution = computed(() => {
  const points = fleet.summary?.vehicleDistribution ?? []
  const total = points.reduce((sum, point) => sum + point.count, 0) || 1
  return points.map((point) => ({
    ...point,
    percent: Math.round((point.count / total) * 100),
    label: vehicleTypeLabel(point.type),
  }))
})

function vehicleTypeLabel(type: string) {
  return (
    {
      SWEEPER: '环卫作业',
      FIRE_TRUCK: '消防应急',
      FORKLIFT: '场内叉车',
      ENGINEERING: '工程车辆',
      PATROL: '园区巡逻',
      PASSENGER_BUS: '营运客车',
      DANGEROUS_GOODS: '危险品车',
    }[type] ?? type
  )
}

async function refresh() {
  await fleet.refresh()
}

function bindStream() {
  fleet.setConnectionStatus('connecting')
  stream = api.openFleetStream()
  stream.onopen = () => fleet.setConnectionStatus('connected')
  stream.onerror = () => {
    fleet.setConnectionStatus('reconnecting')
    void fleet.refresh({ silent: true })
  }
  stream.addEventListener('connected', () => fleet.markHeartbeat())
  stream.addEventListener('heartbeat', () => fleet.markHeartbeat())
  stream.addEventListener('vehicle-position', (event) => {
    const vehicle = parseStreamData<Vehicle>(event)
    if (vehicle) fleet.mergeVehicle(vehicle)
  })
  stream.addEventListener('alarm-created', (event) => {
    const alarm = parseStreamData<Alarm>(event)
    if (alarm) fleet.mergeAlarm(alarm)
  })
}

function parseStreamData<T>(event: Event): T | null {
  try {
    return JSON.parse((event as MessageEvent<string>).data) as T
  } catch {
    return null
  }
}

async function simulate() {
  tickLoading.value = true
  try {
    const result = await api.tick()
    await refresh()
    ElMessage.success(result.message)
  } catch (exception) {
    ElMessage.error(exception instanceof Error ? exception.message : '仿真失败')
  } finally {
    tickLoading.value = false
  }
}

async function resolveAlarm(id: string) {
  try {
    const { value } = await ElMessageBox.prompt('请填写处置结果。', '完成处置', {
      confirmButtonText: '完成处置',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputPlaceholder: '例如：已联系司机纠正',
      inputValidator: (text: string) => {
        const length = (text ?? '').trim().length
        return (length > 0 && length <= 500) || '请填写处理备注（1–500 字）'
      },
      distinguishCancelAndClose: true,
    })
    await fleet.resolve(id, value)
    ElMessage.success(
      isDemoMode ? '处置完成（仅保存在浏览器内存）' : '告警已完成处置并写入审计日志',
    )
  } catch (exception) {
    if (exception === 'cancel' || exception === 'close') return
    ElMessage.error(exception instanceof Error ? exception.message : '处置失败')
  }
}

onMounted(async () => {
  await refresh()
  bindStream()
  pollTimer = window.setInterval(() => {
    if (fleet.connectionStatus !== 'connected') void fleet.refresh({ silent: true })
  }, 5000)
  reconcileTimer = window.setInterval(() => {
    if (fleet.connectionStatus === 'connected') void fleet.refresh({ silent: true })
  }, 30000)
})
onUnmounted(() => {
  window.clearInterval(pollTimer)
  window.clearInterval(reconcileTimer)
  stream?.close()
  stream = null
})
</script>

<template>
  <div class="page dashboard-page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">REAL-TIME COMMAND CENTER</div>
        <h1>车辆运行指挥中心</h1>
        <p>园区与营运车辆统一时空监管 · 数据更新时间 {{ lastUpdated }}</p>
      </div>
      <div class="heading-actions">
        <span
          class="stream-status"
          :class="fleet.connectionStatus"
          :title="fleet.lastHeartbeat ? `最近心跳 ${lastUpdated}` : ''"
        >
          <i></i>{{ connectionLabel }}
        </span>
        <button class="ghost-button" :disabled="fleet.loading" @click="refresh">
          <span class="refresh-icon" :class="{ spinning: fleet.loading }">⟳</span> 刷新数据
        </button>
        <button class="primary-button" :disabled="tickLoading" @click="simulate">
          {{ tickLoading ? '仿真运行中' : '推演车辆位置' }}
        </button>
      </div>
    </section>

    <div v-if="fleet.error" class="error-banner">{{ fleet.error }}</div>

    <section class="metric-grid">
      <MetricCard
        label="纳管车辆"
        :value="fleet.summary?.totalVehicles ?? '—'"
        unit=" 辆"
        trend="园区 + 监管双域"
        tone="cyan"
      />
      <MetricCard
        label="当前在线"
        :value="fleet.summary?.onlineVehicles ?? '—'"
        unit=" 辆"
        :trend="`在线率 ${fleet.summary?.onlineRate ?? 0}%`"
        tone="green"
      />
      <MetricCard
        label="活动告警"
        :value="fleet.summary?.activeAlarms ?? '—'"
        unit=" 条"
        :trend="`${fleet.summary?.criticalAlarms ?? 0} 条严重告警`"
        tone="red"
      />
      <MetricCard
        label="808 监管终端"
        :value="fleet.summary?.regulatedTerminals ?? '—'"
        unit=" 台"
        trend="TCP 长连接接入"
        tone="amber"
      />
    </section>

    <section class="command-grid">
      <article class="panel map-panel">
        <div class="panel-heading">
          <div>
            <span class="panel-index">01</span>
            <strong>实时车辆态势</strong>
          </div>
          <span class="panel-meta">{{ isDemoMode ? 'WGS84 · DEMO SIMULATION / 5S' : 'WGS84 · SSE LIVE / 5s FALLBACK' }}</span>
        </div>
        <CommandMap :vehicles="fleet.vehicles" @select="selectedId = $event.id" />
        <transition name="detail">
          <div v-if="selected" class="vehicle-detail">
            <button @click="selectedId = null">×</button>
            <div class="detail-kicker">{{ selected.vehicleType }}</div>
            <strong>{{ selected.plateNo }}</strong>
            <span>{{ selected.vehicleName }} · 驾驶人 {{ selected.driverName ?? '未绑定' }}</span>
            <div class="detail-stats">
              <span><b>{{ selected.speedKph }}</b> km/h</span>
              <span><b>{{ selected.status }}</b> 状态</span>
              <span><b>{{ selected.riskLevel }}</b> 风险</span>
            </div>
          </div>
        </transition>
      </article>

      <article class="panel alarm-panel">
        <div class="panel-heading">
          <div>
            <span class="panel-index">02</span>
            <strong>实时告警流</strong>
          </div>
          <router-link to="/alarms" class="panel-link">全部告警 →</router-link>
        </div>
        <AlarmFeed :alarms="activeAlarms" compact @resolve="resolveAlarm" />
      </article>
    </section>

    <section class="analytics-grid">
      <article class="panel trend-panel">
        <div class="panel-heading">
          <div>
            <span class="panel-index">03</span>
            <strong>12 小时告警趋势</strong>
          </div>
          <span class="panel-meta">ALARM FREQUENCY</span>
        </div>
        <TrendChart :points="trend" />
      </article>
      <article class="panel distribution-panel">
        <div class="panel-heading">
          <div>
            <span class="panel-index">04</span>
            <strong>车辆结构</strong>
          </div>
          <span class="panel-meta">FLEET MIX</span>
        </div>
        <div class="distribution-list">
          <div v-for="item in distribution" :key="item.type" class="distribution-row">
            <div class="distribution-label"><span>{{ item.label }}</span><b>{{ item.count }}</b></div>
            <div class="distribution-track">
              <span :style="{ width: `${Math.max(item.percent, 4)}%` }"></span>
            </div>
          </div>
        </div>
      </article>
    </section>
  </div>
</template>
