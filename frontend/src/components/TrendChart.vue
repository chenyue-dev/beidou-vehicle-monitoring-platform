<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { init, graphic, use, type ECharts } from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { DashboardSummary } from '../types'

use([LineChart, GridComponent, TooltipComponent, CanvasRenderer])

const props = defineProps<{
  points: DashboardSummary['alarmTrend']
}>()

const chartElement = ref<HTMLDivElement | null>(null)
let chart: ECharts | null = null
let observer: ResizeObserver | null = null

function render() {
  if (!chart) return
  chart.setOption({
    animationDuration: 650,
    grid: { left: 38, right: 18, top: 28, bottom: 28 },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#0c2030',
      borderColor: '#1d4854',
      textStyle: { color: '#d9f7f2' },
    },
    xAxis: {
      type: 'category',
      data: props.points.map((point) => point.hour),
      boundaryGap: false,
      axisLine: { lineStyle: { color: '#1d3542' } },
      axisTick: { show: false },
      axisLabel: { color: '#688391', fontSize: 10 },
    },
    yAxis: {
      type: 'value',
      splitNumber: 3,
      axisLabel: { color: '#688391', fontSize: 10 },
      splitLine: { lineStyle: { color: '#142a37', type: 'dashed' } },
    },
    series: [
      {
        name: '告警数量',
        type: 'line',
        smooth: 0.35,
        symbol: 'circle',
        symbolSize: 5,
        data: props.points.map((point) => point.count),
        lineStyle: { color: '#39d7c1', width: 2 },
        itemStyle: { color: '#9df8e7', borderColor: '#08151f', borderWidth: 2 },
        areaStyle: {
          color: new graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(57, 215, 193, 0.35)' },
            { offset: 1, color: 'rgba(57, 215, 193, 0.01)' },
          ]),
        },
      },
    ],
  })
}

onMounted(() => {
  if (!chartElement.value) return
  chart = init(chartElement.value)
  render()
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(chartElement.value)
})

watch(() => props.points, render, { deep: true })
onUnmounted(() => {
  observer?.disconnect()
  chart?.dispose()
})
</script>

<template>
  <div ref="chartElement" class="trend-chart"></div>
</template>
