<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'
import type { DecodeResult } from '../types'

const rawHex = ref('')
const result = ref<DecodeResult | null>(null)
const loading = ref(false)
const error = ref('')

async function loadSample() {
  try {
    const sample = await api.sampleFrame()
    rawHex.value = sample.hex
    await decode()
  } catch (exception) {
    error.value = exception instanceof Error ? exception.message : '示例报文加载失败'
  }
}

async function decode() {
  if (!rawHex.value.trim()) {
    ElMessage.warning('请输入 JT/T 808 十六进制报文')
    return
  }
  loading.value = true
  error.value = ''
  try {
    result.value = await api.decodeFrame(rawHex.value)
  } catch (exception) {
    result.value = null
    error.value = exception instanceof Error ? exception.message : '报文解析失败'
  } finally {
    loading.value = false
  }
}

onMounted(loadSample)
</script>

<template>
  <div class="page protocol-page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">JT/T 808 PROTOCOL LAB</div>
        <h1>808 报文诊断实验室</h1>
        <p>实时执行 0x7E 转义还原、消息长度校验、异或校验和位置字段解析。</p>
      </div>
      <button class="ghost-button" @click="loadSample">载入示例报文</button>
    </section>

    <section class="protocol-grid">
      <article class="panel protocol-input-panel">
        <div class="panel-heading">
          <div><span class="panel-index">01</span><strong>原始报文</strong></div>
          <span class="panel-meta">HEX INPUT</span>
        </div>
        <textarea
          v-model="rawHex"
          spellcheck="false"
          placeholder="输入 7E...7E 格式的 JT/T 808 报文"
        ></textarea>
        <div class="protocol-controls">
          <span>{{ rawHex.replace(/\s/g, '').length / 2 }} bytes</span>
          <button class="primary-button" :disabled="loading" @click="decode">
            {{ loading ? '解析中…' : '执行协议解析' }}
          </button>
        </div>
        <div v-if="error" class="protocol-error">{{ error }}</div>
      </article>

      <article class="panel protocol-result-panel">
        <div class="panel-heading">
          <div><span class="panel-index">02</span><strong>解析结果</strong></div>
          <span class="panel-meta">STRUCTURED OUTPUT</span>
        </div>
        <template v-if="result">
          <div class="protocol-message-head">
            <div>
              <span>消息 ID</span>
              <strong>{{ result.messageIdHex }}</strong>
            </div>
            <div>
              <span>终端 ID</span>
              <strong>{{ result.terminalId }}</strong>
            </div>
            <div>
              <span>流水号</span>
              <strong>{{ result.serialNumber }}</strong>
            </div>
            <div>
              <span>消息体</span>
              <strong>{{ result.bodyLength }} B</strong>
            </div>
          </div>

          <div v-if="result.location" class="location-decoded">
            <div class="decode-section-title"><span></span>0x0200 位置汇报</div>
            <div class="coordinate-display">
              <div><span>LAT</span><strong>{{ result.location.latitude.toFixed(6) }}</strong></div>
              <div><span>LNG</span><strong>{{ result.location.longitude.toFixed(6) }}</strong></div>
            </div>
            <div class="decode-facts">
              <div><span>速度</span><b>{{ result.location.speedKph }} km/h</b></div>
              <div><span>方向</span><b>{{ result.location.directionDegrees }}°</b></div>
              <div><span>海拔</span><b>{{ result.location.altitudeMeters }} m</b></div>
              <div><span>定位</span><b>{{ result.location.positioned ? '有效' : '无效' }}</b></div>
            </div>
            <div class="alarm-bit-list">
              <span
                v-for="bit in result.location.alarmBits"
                :key="bit"
                class="alarm-bit"
              >{{ bit }}</span>
              <span v-if="result.location.alarmBits.length === 0" class="alarm-bit clear">无报警标志</span>
            </div>
          </div>
        </template>
        <div v-else class="protocol-placeholder">
          <div class="radar-orbit"><span></span></div>
          <p>等待报文输入</p>
        </div>
      </article>
    </section>

    <section class="protocol-pipeline">
      <article><span>01</span><strong>DELIMITER</strong><p>识别 0x7E 帧边界，处理粘包和半包</p></article>
      <article><span>02</span><strong>UNESCAPE</strong><p>还原 7D02 与 7D01 转义序列</p></article>
      <article><span>03</span><strong>CHECKSUM</strong><p>逐字节异或并验证消息完整性</p></article>
      <article><span>04</span><strong>DECODE</strong><p>解析 BCD、坐标与速度等协议字段</p></article>
    </section>
  </div>
</template>
