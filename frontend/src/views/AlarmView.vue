<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/client'
import { isDemoMode } from '../config'
import AlarmFeed from '../components/AlarmFeed.vue'
import { useAuthStore } from '../stores/auth'
import { useFleetStore } from '../stores/fleet'
import type { AlarmLevel, AlarmStatus, AuditLog, DemoDrillKind } from '../types'

const PAGE_SIZE = 12

const fleet = useFleetStore()
const auth = useAuthStore()
const statusFilter = ref<'ALL' | AlarmStatus>('ALL')
const levelFilter = ref<'ALL' | AlarmLevel>('ALL')
const typeFilter = ref('ALL')
const keyword = ref('')
const visibleCount = ref(PAGE_SIZE)
const auditLogs = ref<AuditLog[]>([])
const auditLoading = ref(false)
const drillVehicleId = ref('')
const drillLoading = ref<DemoDrillKind | ''>('')

const statusOptions = [
  { value: 'ALL', label: '全部状态' },
  { value: 'OPEN', label: '待处置' },
  { value: 'ACKNOWLEDGED', label: '处理中' },
  { value: 'RESOLVED', label: '已关闭' },
]
const levelOptions = [
  { value: 'ALL', label: '全部等级' },
  { value: 'CRITICAL', label: '紧急' },
  { value: 'HIGH', label: '高' },
  { value: 'MEDIUM', label: '中' },
  { value: 'LOW', label: '低' },
]
const typeOptions = [
  { value: 'ALL', label: '全部类型' },
  { value: 'EMERGENCY_SOS', label: '紧急报警 / SOS' },
  { value: 'SPEEDING', label: '超速' },
  { value: 'FATIGUE', label: '疲劳驾驶' },
  { value: 'GEOFENCE', label: '围栏' },
  { value: 'DEVICE_OFFLINE', label: '设备离线' },
  { value: 'PARKING_TIMEOUT', label: '异常停车' },
  { value: 'DANGER_WARNING', label: '危险预警' },
  { value: 'ROUTE_DEVIATION', label: '路线偏离' },
  { value: 'DEVICE_FAULT', label: '设备故障' },
]
const auditActionLabels: Record<string, string> = {
  ALARM_ACKNOWLEDGE: '确认报警',
  ALARM_RESOLVE: '完成处置',
  ALARM_SETTINGS_UPDATE: '修改报警规则',
  DEMO_ALARM_SIMULATED: '报警演练',
  TERMINAL_BIND: '绑定终端',
  TERMINAL_UNBIND: '解绑终端',
}

const openCount = computed(() => fleet.alarms.filter((alarm) => alarm.status === 'OPEN').length)
const handlingCount = computed(
  () => fleet.alarms.filter((alarm) => alarm.status === 'ACKNOWLEDGED').length,
)
const resolvedCount = computed(
  () => fleet.alarms.filter((alarm) => alarm.status === 'RESOLVED').length,
)
const filteredAlarms = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  return fleet.alarms.filter((alarm) => {
    if (statusFilter.value !== 'ALL' && alarm.status !== statusFilter.value) return false
    if (levelFilter.value !== 'ALL' && alarm.level !== levelFilter.value) return false
    if (typeFilter.value !== 'ALL' && alarm.type !== typeFilter.value) return false
    if (!query) return true
    return [
      alarm.vehiclePlate,
      alarm.vehicleName,
      alarm.summary,
      alarm.type,
      alarm.assignee ?? '',
      alarm.handlingNote ?? '',
    ].some((value) => value.toLowerCase().includes(query))
  })
})
const visibleAlarms = computed(() => filteredAlarms.value.slice(0, visibleCount.value))
const drillVehicles = computed(() =>
  fleet.vehicles.filter((vehicle) => vehicle.status === 'ONLINE' || vehicle.status === 'IDLE'),
)
const showDrill = computed(() => isDemoMode && auth.isAdmin)
const drillLabels: Record<DemoDrillKind, string> = {
  terminal_sos: '紧急报警 SOS',
  terminal_speeding: '终端超速报警',
  terminal_danger: '危险预警',
  terminal_device_fault: '设备故障',
  offline: '设备离线',
}
const hasActiveFilters = computed(
  () =>
    statusFilter.value !== 'ALL' ||
    levelFilter.value !== 'ALL' ||
    typeFilter.value !== 'ALL' ||
    keyword.value.trim().length > 0,
)

watch([statusFilter, levelFilter, typeFilter, keyword], () => {
  visibleCount.value = PAGE_SIZE
})
watch(
  drillVehicles,
  (vehicles) => {
    if (!vehicles.some((vehicle) => vehicle.id === drillVehicleId.value)) {
      drillVehicleId.value = vehicles[0]?.id ?? ''
    }
  },
  { immediate: true },
)

function errorText(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

function isPromptCancel(error: unknown) {
  return error === 'cancel' || error === 'close'
}

function noteOf(id: string) {
  return fleet.alarms.find((alarm) => alarm.id === id)?.handlingNote ?? ''
}

async function loadAudit() {
  auditLoading.value = true
  try {
    auditLogs.value = await api.auditLogs()
  } catch (error) {
    ElMessage.error(errorText(error, '审计记录加载失败'))
  } finally {
    auditLoading.value = false
  }
}

async function refreshAll() {
  await fleet.refresh()
  await loadAudit()
}

async function runDrill(kind: DemoDrillKind) {
  if (!drillVehicleId.value || drillLoading.value) return
  drillLoading.value = kind
  try {
    await api.simulateDrill(kind, drillVehicleId.value)
    await fleet.refresh()
    await loadAudit()
    ElMessage.success(`已模拟${drillLabels[kind]}，告警已进入处置队列`)
  } catch (error) {
    ElMessage.error(errorText(error, '演练失败'))
  } finally {
    drillLoading.value = ''
  }
}

async function acknowledge(id: string) {
  try {
    const { value } = await ElMessageBox.prompt(
      '确认已知悉该报警，可补充初步判断或联系司机的情况。',
      '确认处理',
      {
        confirmButtonText: '确认处理',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValue: noteOf(id),
        inputPlaceholder: '例如：已电话联系司机核实',
        inputValidator: (text: string) =>
          (text ?? '').trim().length <= 500 || '处理备注不能超过 500 字',
        distinguishCancelAndClose: true,
      },
    )
    await fleet.acknowledge(id, value)
    await loadAudit()
    ElMessage.success(
      isDemoMode
        ? '已确认处理。演示数据仅保存在当前浏览器内存中，刷新后恢复'
        : '已确认处理，操作人、时间和备注已写入审计',
    )
  } catch (error) {
    if (isPromptCancel(error)) return
    ElMessage.error(errorText(error, '确认失败'))
  }
}

async function resolve(id: string) {
  try {
    const { value } = await ElMessageBox.prompt(
      '请填写处置结果，例如：已联系司机纠正、已核实为误报、已现场处理。',
      '完成处置',
      {
        confirmButtonText: '完成处置',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValue: noteOf(id),
        inputPlaceholder: '请填写处理备注（必填，最多 500 字）',
        inputValidator: (text: string) => {
          const length = (text ?? '').trim().length
          return (length > 0 && length <= 500) || '请填写处理备注（1–500 字）'
        },
        distinguishCancelAndClose: true,
      },
    )
    await fleet.resolve(id, value)
    await loadAudit()
    ElMessage.success(
      isDemoMode
        ? '处置完成。演示数据仅保存在当前浏览器内存中，刷新后恢复'
        : '处置完成，操作人、时间和备注已写入审计',
    )
  } catch (error) {
    if (isPromptCancel(error)) return
    ElMessage.error(errorText(error, '处置失败'))
  }
}

function clearFilters() {
  statusFilter.value = 'ALL'
  levelFilter.value = 'ALL'
  typeFilter.value = 'ALL'
  keyword.value = ''
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(new Date(value))
}

onMounted(async () => {
  if (!fleet.alarms.length) await fleet.refresh()
  await loadAudit()
})
</script>

<template>
  <div class="page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">ALARM OPERATIONS</div>
        <h1>告警处置中心</h1>
        <p v-if="isDemoMode">
          浏览器演示：规则与处置仅保存在当前页面内存，刷新后恢复；完整后端会按租户持久化并写审计。
        </p>
        <p v-else>从感知到闭环，保留每一次人工处置、处理备注与操作审计。</p>
      </div>
      <button class="ghost-button" @click="refreshAll">刷新告警</button>
    </section>

    <section class="alarm-summary-grid">
      <div class="summary-strip critical"><span>待处置</span><strong>{{ openCount }}</strong><small>OPEN</small></div>
      <div class="summary-strip warning"><span>处理中</span><strong>{{ handlingCount }}</strong><small>IN PROGRESS</small></div>
      <div class="summary-strip success"><span>已闭环</span><strong>{{ resolvedCount }}</strong><small>RESOLVED</small></div>
    </section>

    <section v-if="showDrill" class="panel drill-panel">
      <div class="panel-heading">
        <div><span class="panel-index">DRILL</span><strong>报警演练控制台</strong></div>
        <span class="panel-meta">DEMO ONLY · SIMULATED DATA</span>
      </div>
      <div class="drill-body">
        <p class="drill-hint">
          用于公开演示终端报警位和设备离线流程：这里只在浏览器内模拟，不会连接真实终端，也不代表后端在生产环境自动判定。数据刷新后恢复。
        </p>
        <div class="drill-controls">
          <label>
            <span>演练车辆（在线 / 待机）</span>
            <select v-model="drillVehicleId" :disabled="Boolean(drillLoading)">
              <option v-for="vehicle in drillVehicles" :key="vehicle.id" :value="vehicle.id">
                {{ vehicle.plateNo }} · {{ vehicle.vehicleName }}
              </option>
            </select>
          </label>
          <div class="drill-buttons">
            <button
              class="drill-button danger"
              type="button"
              :disabled="Boolean(drillLoading) || !drillVehicleId"
              @click="runDrill('terminal_sos')"
            >
              {{ drillLoading === 'terminal_sos' ? '模拟中…' : '紧急报警 SOS' }}
            </button>
            <button
              class="drill-button"
              type="button"
              :disabled="Boolean(drillLoading) || !drillVehicleId"
              @click="runDrill('terminal_speeding')"
            >
              {{ drillLoading === 'terminal_speeding' ? '模拟中…' : '终端超速' }}
            </button>
            <button
              class="drill-button"
              type="button"
              :disabled="Boolean(drillLoading) || !drillVehicleId"
              @click="runDrill('terminal_danger')"
            >
              {{ drillLoading === 'terminal_danger' ? '模拟中…' : '危险预警' }}
            </button>
            <button
              class="drill-button"
              type="button"
              :disabled="Boolean(drillLoading) || !drillVehicleId"
              @click="runDrill('terminal_device_fault')"
            >
              {{ drillLoading === 'terminal_device_fault' ? '模拟中…' : '设备故障' }}
            </button>
            <button
              class="drill-button warning"
              type="button"
              :disabled="Boolean(drillLoading) || !drillVehicleId"
              @click="runDrill('offline')"
            >
              {{ drillLoading === 'offline' ? '模拟中…' : '模拟设备离线' }}
            </button>
          </div>
        </div>
        <p class="drill-footnote">
          前四个按钮生成 TERMINAL_REPORT 终端来源工单；“模拟设备离线”生成平台规则工单，并把所选车辆标记为离线。
        </p>
      </div>
    </section>

    <section class="panel alarm-table-panel">
      <div class="panel-heading">
        <div><span class="panel-index">01</span><strong>告警处置队列</strong></div>
        <span class="panel-meta">
          {{ isDemoMode ? 'DEMO MEMORY · NO SERVER AUDIT' : 'TENANT ISOLATED · AUDIT ENABLED' }}
        </span>
      </div>

      <div class="alarm-filter-bar">
        <label>
          <span>状态</span>
          <select v-model="statusFilter">
            <option v-for="option in statusOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </label>
        <label>
          <span>等级</span>
          <select v-model="levelFilter">
            <option v-for="option in levelOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </label>
        <label>
          <span>类型</span>
          <select v-model="typeFilter">
            <option v-for="option in typeOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </label>
        <label class="alarm-keyword">
          <span>搜索</span>
          <input v-model="keyword" type="search" placeholder="车牌、车辆、摘要、处理人或备注" />
        </label>
        <button v-if="hasActiveFilters" class="text-button" type="button" @click="clearFilters">
          清除筛选
        </button>
      </div>

      <div class="alarm-list-meta">
        显示 {{ filteredAlarms.length }} / {{ fleet.alarms.length }} 条，按“未闭环优先、等级从高到低、时间倒序”排列。
      </div>

      <AlarmFeed
        :alarms="visibleAlarms"
        @acknowledge="acknowledge"
        @resolve="resolve"
      />
      <div v-if="filteredAlarms.length > visibleCount" class="alarm-load-more">
        <button class="ghost-button" type="button" @click="visibleCount += PAGE_SIZE">
          加载更多
        </button>
      </div>
    </section>

    <section class="panel audit-panel">
      <div class="panel-heading">
        <div><span class="panel-index">02</span><strong>操作审计</strong></div>
        <span class="panel-meta">
          {{ isDemoMode ? 'DEMO MEMORY · LATEST 100' : 'LATEST 100 · TENANT SCOPED' }}
        </span>
      </div>
      <div v-if="auditLogs.length" class="audit-list">
        <article v-for="log in auditLogs" :key="log.id" class="audit-row">
          <div class="audit-row-head">
            <span class="audit-action">{{ auditActionLabels[log.action] ?? log.action }}</span>
            <span>{{ formatDateTime(log.createdAt) }}</span>
          </div>
          <p>{{ log.detail }}</p>
          <small>操作人 {{ log.actor }} · {{ log.targetType }} / {{ log.targetId }}</small>
        </article>
      </div>
      <div v-else class="empty-state">
        暂无审计记录{{ auditLoading ? '，正在加载…' : '；完成一次处置后在此显示' }}
      </div>
    </section>
  </div>
</template>
