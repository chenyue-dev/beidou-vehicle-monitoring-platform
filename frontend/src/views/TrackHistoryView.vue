<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'
import TrackPlaybackMap from '../components/TrackPlaybackMap.vue'
import { isDemoMode } from '../config'
import { useFleetStore } from '../stores/fleet'
import type { TrackResponse } from '../types'

const fleet = useFleetStore()
const selectedVehicleId = ref('')
const defaultTrackWindowMinutes = isDemoMode ? 10 : 2 * 60
const fromLocal = ref(toLocalInput(new Date(Date.now() - defaultTrackWindowMinutes * 60 * 1000)))
const toLocal = ref(toLocalInput(new Date()))
const loading = ref(false)
const error = ref('')
const track = ref<TrackResponse | null>(null)
const playing = ref(false)
const speedMultiplier = ref(1)
const playheadMs = ref(0)
const speedOptions = [1, 2, 4, 8]

let animationFrame = 0
let lastFrameAt = 0

const points = computed(() => track.value?.points ?? [])
const actualFrom = computed(() => points.value[0]?.reportedAt ?? track.value?.from ?? '')
const actualTo = computed(
  () => points.value[points.value.length - 1]?.reportedAt ?? track.value?.to ?? '',
)
const timelineMs = computed(() => {
  if (points.value.length < 2) return 0
  return (
    new Date(points.value[points.value.length - 1].reportedAt).getTime() -
    new Date(points.value[0].reportedAt).getTime()
  )
})
const timelineStart = computed(() =>
  points.value.length ? new Date(points.value[0].reportedAt).getTime() : 0,
)
const currentPoint = computed(() => {
  if (!points.value.length) return null
  const target = timelineStart.value + playheadMs.value
  let low = 0
  let high = points.value.length - 1
  let result = 0
  while (low <= high) {
    const middle = Math.floor((low + high) / 2)
    if (new Date(points.value[middle].reportedAt).getTime() <= target) {
      result = middle
      low = middle + 1
    } else {
      high = middle - 1
    }
  }
  return points.value[result]
})
const progressPercent = computed(() =>
  timelineMs.value ? Math.min(100, (playheadMs.value / timelineMs.value) * 100) : 0,
)
const currentTimeText = computed(() =>
  currentPoint.value ? formatDateTime(currentPoint.value.reportedAt) : '--',
)
const elapsedText = computed(() => formatDuration(playheadMs.value))

function toLocalInput(date: Date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16)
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

function formatDuration(milliseconds: number) {
  const totalSeconds = Math.max(0, Math.floor(milliseconds / 1000))
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  return [hours, minutes, seconds].map((value) => String(value).padStart(2, '0')).join(':')
}

function applyQuickRange(minutes: number) {
  const end = new Date()
  fromLocal.value = toLocalInput(new Date(end.getTime() - minutes * 60 * 1000))
  toLocal.value = toLocalInput(end)
}

function resetRange() {
  applyQuickRange(defaultTrackWindowMinutes)
}

async function queryTrack() {
  if (!selectedVehicleId.value) {
    ElMessage.warning('请选择车辆')
    return
  }
  const from = new Date(fromLocal.value)
  const to = new Date(toLocal.value)
  if (!Number.isFinite(from.getTime()) || !Number.isFinite(to.getTime()) || from >= to) {
    ElMessage.warning('请选择有效的开始和结束时间')
    return
  }
  pausePlayback()
  loading.value = true
  error.value = ''
  try {
    track.value = await api.track(selectedVehicleId.value, from.toISOString(), to.toISOString())
    playheadMs.value = 0
    if (!track.value.points.length) {
      ElMessage.info('该时间段内暂无轨迹点')
    }
  } catch (exception) {
    error.value = exception instanceof Error ? exception.message : '轨迹查询失败'
    track.value = null
  } finally {
    loading.value = false
  }
}

function togglePlayback() {
  if (!points.value.length) return
  if (playing.value) {
    pausePlayback()
    return
  }
  if (playheadMs.value >= timelineMs.value) playheadMs.value = 0
  playing.value = true
  lastFrameAt = 0
  animationFrame = requestAnimationFrame(playbackFrame)
}

function playbackFrame(now: number) {
  if (!playing.value) return
  if (!lastFrameAt) lastFrameAt = now
  playheadMs.value = Math.min(
    timelineMs.value,
    playheadMs.value + (now - lastFrameAt) * speedMultiplier.value,
  )
  lastFrameAt = now
  if (playheadMs.value >= timelineMs.value) {
    pausePlayback()
    return
  }
  animationFrame = requestAnimationFrame(playbackFrame)
}

function pausePlayback() {
  playing.value = false
  cancelAnimationFrame(animationFrame)
  animationFrame = 0
  lastFrameAt = 0
}

function seek(event: Event) {
  pausePlayback()
  playheadMs.value = Number((event.target as HTMLInputElement).value)
}

function setSpeed(speed: number) {
  speedMultiplier.value = speed
}

onMounted(async () => {
  if (!fleet.vehicles.length) await fleet.refresh()
  selectedVehicleId.value =
    fleet.vehicles.find((vehicle) => vehicle.status === 'ONLINE')?.id ?? fleet.vehicles[0]?.id ?? ''
})

onUnmounted(pausePlayback)
</script>

<template>
  <div class="page track-page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">HISTORICAL TRACE / PLAYBACK</div>
        <h1>车辆历史轨迹</h1>
        <p v-if="isDemoMode">演示模式：车辆沿真实道路预设路线模拟行驶，仅展示最近 10 分钟轨迹；完整后端支持最长 30 天查询（自动降采样）。</p>
        <p v-else>按终端上报时间查询位置、方向与速度，沿实际时间轴重放车辆行程；长区间会自动降采样。</p>
      </div>
      <span class="panel-meta">{{ isDemoMode ? 'DEMO ROUTES · LAST 10 MIN' : 'MAX 30D · 5000 POINTS' }}</span>
    </section>

    <section class="panel track-query-panel">
      <div class="track-query-form">
        <label>
          <span>车辆</span>
          <select v-model="selectedVehicleId">
            <option v-for="vehicle in fleet.vehicles" :key="vehicle.id" :value="vehicle.id">
              {{ vehicle.plateNo }} · {{ vehicle.vehicleName }}
            </option>
          </select>
        </label>
        <label>
          <span>开始时间</span>
          <input v-model="fromLocal" type="datetime-local" />
        </label>
        <label>
          <span>结束时间</span>
          <input v-model="toLocal" type="datetime-local" />
        </label>
        <button class="ghost-button" type="button" @click="resetRange">
          {{ isDemoMode ? '最近 10 分钟' : '最近 2 小时' }}
        </button>
        <button
          v-if="!isDemoMode"
          class="ghost-button"
          type="button"
          @click="applyQuickRange(30 * 24 * 60)"
        >
          最近 30 天
        </button>
        <button class="primary-button" type="button" :disabled="loading" @click="queryTrack">
          {{ loading ? '轨迹查询中' : '查询轨迹' }}
        </button>
      </div>
      <div v-if="error" class="track-error">{{ error }}</div>
    </section>

    <div v-if="track" class="track-summary-strip">
      <div><span>车辆</span><strong>{{ track.vehicle.plateNo }}</strong></div>
      <div><span>轨迹点</span><strong>{{ track.pointCount }}</strong></div>
      <div><span>行驶里程</span><strong>{{ track.distanceKm.toFixed(3) }} <small>km</small></strong></div>
      <div><span>时间范围</span><strong>{{ formatDateTime(actualFrom) }} — {{ formatDateTime(actualTo) }}</strong></div>
    </div>

    <div v-if="track?.downsampled" class="track-sampling-note">
      时间范围较长，已自动降采样：原始 {{ track.rawPointCount }} 个点，当前返回 {{ track.pointCount }} 个点（每 {{ track.samplingStride }} 个点保留 1 个），里程按采样点估算。
    </div>

    <section class="track-workspace">
      <article class="panel track-map-panel">
        <div class="panel-heading">
          <div><span class="panel-index">01</span><strong>轨迹地图</strong></div>
          <span class="panel-meta">{{ currentPoint ? 'PLAYBACK ACTIVE' : 'WAITING FOR TRACK' }}</span>
        </div>
        <TrackPlaybackMap :points="points" :current-point="currentPoint" />
      </article>

      <article class="panel track-console-panel">
        <div class="panel-heading">
          <div><span class="panel-index">02</span><strong>时间轴回放</strong></div>
          <span class="panel-meta">{{ speedMultiplier }}× SPEED</span>
        </div>
        <div class="track-console">
          <div v-if="!track" class="track-empty">
            <span class="track-radar"></span>
            <strong>选择车辆与时间范围</strong>
            <p>查询后将在这里生成可拖动的时间轴。</p>
          </div>
          <div v-else-if="!points.length" class="track-empty">
            <span class="track-radar"></span>
            <strong>暂无历史轨迹</strong>
            <p>等待实时位置上报后重新查询。</p>
          </div>
          <template v-else>
            <div class="playback-clock">
              <span>回放时刻</span>
              <strong>{{ currentTimeText }}</strong>
              <small>+{{ elapsedText }} / {{ formatDuration(timelineMs) }}</small>
            </div>

            <div class="track-timeline">
              <input
                class="timeline-range"
                type="range"
                min="0"
                :max="Math.max(timelineMs, 1)"
                step="1"
                :value="playheadMs"
                :style="{ '--progress': `${progressPercent}%` }"
                aria-label="回放进度"
                @input="seek"
              />
              <div class="timeline-labels">
                <span>{{ formatDateTime(points[0].reportedAt) }}</span>
                <span>{{ formatDateTime(points[points.length - 1].reportedAt) }}</span>
              </div>
            </div>

            <div class="playback-controls">
              <button class="playback-toggle" type="button" @click="togglePlayback">
                <span>{{ playing ? 'Ⅱ' : '▶' }}</span>
                {{ playing ? '暂停' : '播放' }}
              </button>
              <div class="speed-switcher">
                <button
                  v-for="speed in speedOptions"
                  :key="speed"
                  type="button"
                  :class="{ active: speedMultiplier === speed }"
                  @click="setSpeed(speed)"
                >
                  {{ speed }}×
                </button>
              </div>
            </div>

            <div v-if="currentPoint" class="playback-stats">
              <div>
                <span>当前速度</span>
                <strong>{{ currentPoint.speedKph.toFixed(1) }} <small>km/h</small></strong>
              </div>
              <div>
                <span>行驶方向</span>
                <strong>{{ currentPoint.directionDegrees.toFixed(0) }}°</strong>
              </div>
              <div>
                <span>当前位置</span>
                <strong class="coordinate-value">
                  {{ currentPoint.longitude.toFixed(5) }}, {{ currentPoint.latitude.toFixed(5) }}
                </strong>
              </div>
            </div>
          </template>
        </div>
      </article>
    </section>
  </div>
</template>
