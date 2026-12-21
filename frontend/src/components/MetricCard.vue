<script setup lang="ts">
defineProps<{
  label: string
  value: string | number
  unit?: string
  trend?: string
  tone?: 'cyan' | 'amber' | 'red' | 'green'
}>()
</script>

<template>
  <article class="metric-card" :class="`tone-${tone ?? 'cyan'}`">
    <div class="metric-watermark">{{ String(value).padStart(2, '0').slice(-2) }}</div>
    <div class="metric-label">
      <span class="metric-notch"></span>
      {{ label }}
    </div>
    <div class="metric-value">
      {{ value }}<small v-if="unit">{{ unit }}</small>
    </div>
    <div class="metric-footer">
      <span>{{ trend ?? '实时汇总' }}</span>
      <span class="metric-line"></span>
    </div>
  </article>
</template>
