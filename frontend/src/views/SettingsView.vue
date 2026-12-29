<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'
import { isDemoMode } from '../config'
import { useAuthStore } from '../stores/auth'
import type { AlarmSettings, AlarmSettingsUpdate } from '../types'

const auth = useAuthStore()
const loading = ref(true)
const saving = ref(false)
const loadError = ref('')
const settings = reactive<AlarmSettingsUpdate>(defaults())
const meta = ref<Pick<AlarmSettings, 'updatedBy' | 'updatedAt' | 'version'>>({
  updatedBy: null,
  updatedAt: null,
  version: 0,
})
const canEdit = computed(() => auth.isAdmin)
const updatedAtText = computed(() =>
  meta.value.updatedAt
    ? new Intl.DateTimeFormat('zh-CN', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        hour12: false,
      }).format(new Date(meta.value.updatedAt))
    : '尚未修改，使用系统默认值',
)

function defaults(): AlarmSettingsUpdate {
  return {
    speedingThresholdKph: 40,
    offlineThresholdMinutes: 10,
    parkingSpeedThresholdKph: 1,
    parkingTimeoutMinutes: 10,
    fatigueSpeedThresholdKph: 5,
    fatigueDrivingLimitMinutes: 240,
    geofenceEnabled: true,
    geofenceName: '高空作业禁行区',
    geofenceMinLatitude: 30.895,
    geofenceMaxLatitude: 30.9,
    geofenceMinLongitude: 121.88,
    geofenceMaxLongitude: 121.888,
  }
}

function assign(response: AlarmSettings) {
  Object.assign(settings, {
    speedingThresholdKph: response.speedingThresholdKph,
    offlineThresholdMinutes: response.offlineThresholdMinutes,
    parkingSpeedThresholdKph: response.parkingSpeedThresholdKph,
    parkingTimeoutMinutes: response.parkingTimeoutMinutes,
    fatigueSpeedThresholdKph: response.fatigueSpeedThresholdKph,
    fatigueDrivingLimitMinutes: response.fatigueDrivingLimitMinutes,
    geofenceEnabled: response.geofenceEnabled,
    geofenceName: response.geofenceName,
    geofenceMinLatitude: response.geofenceMinLatitude,
    geofenceMaxLatitude: response.geofenceMaxLatitude,
    geofenceMinLongitude: response.geofenceMinLongitude,
    geofenceMaxLongitude: response.geofenceMaxLongitude,
  })
  meta.value = {
    updatedBy: response.updatedBy,
    updatedAt: response.updatedAt,
    version: response.version,
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    assign(await api.alarmSettings())
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : '报警规则加载失败'
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!canEdit.value) return
  saving.value = true
  try {
    assign(await api.updateAlarmSettings({ ...settings, geofenceName: settings.geofenceName.trim() }))
    ElMessage.success(
      isDemoMode
        ? '已保存。当前为浏览器演示，刷新后恢复默认配置'
        : '阈值已保存并立即生效，变更已写入审计',
    )
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page settings-page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">ALARM RULE CONFIGURATION</div>
        <h1>报警阈值配置</h1>
        <p>按租户统一配置平台规则阈值；保存后作用于后续上报，不改写历史报警。</p>
      </div>
      <div class="heading-actions">
        <button class="ghost-button" :disabled="loading" @click="load">重新读取</button>
        <button class="primary-button" :disabled="loading || saving || !canEdit" @click="save">
          {{ saving ? '保存中…' : '保存并生效' }}
        </button>
      </div>
    </section>

    <div v-if="isDemoMode" class="settings-note">
      演示模式：阈值仅在当前浏览器内存中生效，刷新页面后恢复默认值；不会修改服务器配置。演示中会重新评估超速、围栏、停车和疲劳规则。
    </div>
    <div v-if="!canEdit" class="settings-note warning">
      当前账号为「{{ auth.roleLabel || '只读角色' }}」，只能查看阈值；修改报警规则需要平台管理员（FLEET_ADMIN）。
    </div>
    <div v-if="loadError" class="error-banner">{{ loadError }}</div>

    <div class="settings-grid" :class="{ loading }">
      <section class="panel">
        <div class="panel-heading">
          <div><span class="panel-index">01</span><strong>超速与离线</strong></div>
          <span class="panel-meta">SPEED · OFFLINE</span>
        </div>
        <div class="settings-fields">
          <label class="settings-field">
            <span>超速阈值（km/h）</span>
            <input v-model.number="settings.speedingThresholdKph" type="number" min="1" max="200" step="0.5" :disabled="!canEdit" />
            <small>平台按该速度判定超速；终端上报的“超速报警”位会直接生成终端来源工单。</small>
          </label>
          <label class="settings-field">
            <span>离线阈值（分钟）</span>
            <input v-model.number="settings.offlineThresholdMinutes" type="number" min="1" max="1440" step="1" :disabled="!canEdit" />
            <small>车辆最后心跳超过该时长后标记离线并生成告警，由后端定时扫描执行。</small>
          </label>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div><span class="panel-index">02</span><strong>异常停车</strong></div>
          <span class="panel-meta">PARKING</span>
        </div>
        <div class="settings-fields">
          <label class="settings-field">
            <span>停车速度阈值（km/h）</span>
            <input v-model.number="settings.parkingSpeedThresholdKph" type="number" min="0" max="50" step="0.1" :disabled="!canEdit" />
            <small>速度不高于该值时视为静止。</small>
          </label>
          <label class="settings-field">
            <span>持续停车时长（分钟）</span>
            <input v-model.number="settings.parkingTimeoutMinutes" type="number" min="1" max="1440" step="1" :disabled="!canEdit" />
            <small>静止持续达到该时长后生成一张异常停车告警，未闭环前不重复生成。</small>
          </label>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div><span class="panel-index">03</span><strong>疲劳驾驶</strong></div>
          <span class="panel-meta">FATIGUE</span>
        </div>
        <div class="settings-fields">
          <label class="settings-field">
            <span>疲劳判定速度阈值（km/h）</span>
            <input v-model.number="settings.fatigueSpeedThresholdKph" type="number" min="0" max="100" step="0.1" :disabled="!canEdit" />
            <small>速度高于该值视为行驶中；当前是简化的连续行驶规则。</small>
          </label>
          <label class="settings-field">
            <span>连续驾驶时长（分钟）</span>
            <input v-model.number="settings.fatigueDrivingLimitMinutes" type="number" min="1" max="1440" step="1" :disabled="!canEdit" />
            <small>连续行驶达到该时长后生成疲劳驾驶告警；速度回落到阈值以下会重置计时。</small>
          </label>
        </div>
      </section>

      <section class="panel">
        <div class="panel-heading">
          <div><span class="panel-index">04</span><strong>电子围栏</strong></div>
          <span class="panel-meta">GEOFENCE</span>
        </div>
        <div class="settings-fields">
          <label class="settings-toggle">
            <input v-model="settings.geofenceEnabled" type="checkbox" :disabled="!canEdit" />
            <span>启用矩形禁行区规则（进入即触发）</span>
          </label>
          <label class="settings-field">
            <span>围栏名称</span>
            <input v-model="settings.geofenceName" type="text" maxlength="60" :disabled="!canEdit" />
            <small>告警摘要中显示该名称。</small>
          </label>
          <div class="settings-coordinate-grid">
            <label class="settings-field">
              <span>最小纬度</span>
              <input v-model.number="settings.geofenceMinLatitude" type="number" min="-90" max="90" step="0.000001" :disabled="!canEdit" />
            </label>
            <label class="settings-field">
              <span>最大纬度</span>
              <input v-model.number="settings.geofenceMaxLatitude" type="number" min="-90" max="90" step="0.000001" :disabled="!canEdit" />
            </label>
            <label class="settings-field">
              <span>最小经度</span>
              <input v-model.number="settings.geofenceMinLongitude" type="number" min="-180" max="180" step="0.000001" :disabled="!canEdit" />
            </label>
            <label class="settings-field">
              <span>最大经度</span>
              <input v-model.number="settings.geofenceMaxLongitude" type="number" min="-180" max="180" step="0.000001" :disabled="!canEdit" />
            </label>
          </div>
        </div>
      </section>

      <section class="panel settings-rules-panel">
        <div class="panel-heading">
          <div><span class="panel-index">05</span><strong>规则来源与边界</strong></div>
          <span class="panel-meta">RULES &amp; SCOPE</span>
        </div>
        <div class="settings-rules">
          <p><b>平台规则（PLATFORM_RULE）</b>：后端根据位置、速度、时间和围栏配置计算超速、围栏、离线、停车、疲劳；阈值取自本页并保存到数据库。</p>
          <p><b>终端上报（TERMINAL_REPORT）</b>：JT/T 808 0x0200 报警位解析后生成工单，包含紧急报警/SOS、超速、疲劳、危险预警、区域越界、路线偏离、超时停车及设备故障等 22 个报警位。</p>
          <p><b>去重</b>：同一车辆、同一报警类型已有未闭环工单时，终端和平台不会重复生成。</p>
          <p><b>当前不处理</b>：政府监管端汇总、JT/T 809 上报、按车型/单车的差异化阈值、驾驶时长真实统计、视频与司机行为识别。</p>
          <p><b>浏览器演示</b>：自动评估超速、围栏、停车和疲劳规则；离线巡检仍由完整后端的定时任务执行。演示版管理员的“报警演练控制台”可手动模拟终端报警位和离线工单，均明确标注为演练模拟，不代表真实终端连接。</p>
        </div>
      </section>
    </div>

    <div class="settings-footer">
      <span>最近修改：{{ updatedAtText }}</span>
      <span v-if="meta.updatedBy">修改人：{{ meta.updatedBy }}</span>
      <span>规则版本：v{{ meta.version }}</span>
    </div>
  </div>
</template>
