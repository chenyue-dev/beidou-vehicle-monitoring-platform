<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useFleetStore } from '../stores/fleet'
import type { Vehicle } from '../types'

const fleet = useFleetStore()
const selected = computed(() => fleet.vehicles)

const typeLabels: Record<string, string> = {
  SWEEPER: '环卫作业车',
  FIRE_TRUCK: '消防应急车',
  FORKLIFT: '场内叉车',
  ENGINEERING: '工程作业车',
  PATROL: '园区巡逻车',
  PASSENGER_BUS: '营运客车',
  DANGEROUS_GOODS: '危险品运输车',
}

function statusText(vehicle: Vehicle) {
  return { ONLINE: '运行中', IDLE: '待命', OFFLINE: '离线', MAINTENANCE: '维保中' }[vehicle.status]
}

onMounted(() => {
  if (!fleet.vehicles.length) fleet.refresh()
})
</script>

<template>
  <div class="page">
    <section class="page-heading">
      <div>
        <div class="eyebrow">FLEET ASSET REGISTRY</div>
        <h1>车辆资产与终端台账</h1>
        <p>统一管理车辆、驾驶人、北斗终端和服务版本。</p>
      </div>
      <button class="primary-button" @click="fleet.refresh()">同步最新状态</button>
    </section>

    <section class="panel fleet-table-panel">
      <div class="panel-heading">
        <div><span class="panel-index">01</span><strong>纳管车辆清单</strong></div>
        <span class="panel-meta">{{ selected.length }} VEHICLES</span>
      </div>
      <el-table :data="selected" class="fleet-table" row-key="id">
        <el-table-column label="车辆" min-width="190">
          <template #default="{ row }">
            <div class="plate-cell">
              <span class="plate-badge">{{ row.plateNo }}</span>
              <small>{{ row.vehicleName }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="车辆类型" min-width="130">
          <template #default="{ row }">{{ typeLabels[row.vehicleType] ?? row.vehicleType }}</template>
        </el-table-column>
        <el-table-column label="北斗终端" min-width="150">
          <template #default="{ row }">
            <span class="terminal-id">{{ row.terminalId ?? '未绑定' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="业务域" min-width="110">
          <template #default="{ row }">
            <span :class="['edition-tag', row.edition.toLowerCase()]">
              {{ row.edition === 'PARK' ? '园区版' : '营运监管' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="driverName" label="驾驶人" min-width="100" />
        <el-table-column label="运行状态" min-width="105">
          <template #default="{ row }">
            <span :class="['status-pill', row.status.toLowerCase()]">
              <i></i>{{ statusText(row) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="速度" width="95">
          <template #default="{ row }">{{ row.speedKph }} <small>km/h</small></template>
        </el-table-column>
        <el-table-column label="风险" width="90">
          <template #default="{ row }">
            <span :class="['risk-tag', row.riskLevel.toLowerCase()]">{{ row.riskLevel }}</span>
          </template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>
