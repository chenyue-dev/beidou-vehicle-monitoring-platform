<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isDemoMode } from '../config'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const now = ref(new Date())
let timer = 0

const dateText = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    weekday: 'short',
  }).format(now.value),
)
const timeText = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(now.value),
)

const navItems = computed(() => {
  const items = [
    { to: '/', label: '指挥中心', mark: '01' },
    { to: '/fleet', label: '车辆资产', mark: '02' },
    { to: '/tracks', label: '历史轨迹', mark: '03' },
    { to: '/alarms', label: '告警中心', mark: '04' },
    { to: '/protocol', label: '808 协议实验室', mark: '05' },
  ]
  if (auth.isAdmin) {
    items.push({ to: '/settings', label: '阈值配置', mark: '06' })
  }
  return items
})

function logout() {
  auth.logout()
  router.push('/login')
}

onMounted(() => {
  timer = window.setInterval(() => (now.value = new Date()), 1000)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<template>
  <div class="app-frame">
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-orbit">
          <span class="brand-core"></span>
        </div>
        <div>
          <div class="brand-name">北斗智联</div>
          <div class="brand-subtitle">BEIDOU FLEET OS</div>
        </div>
      </div>

      <div class="edition-chip">
        <span class="pulse-dot"></span>
        <span>企业车队安全监管</span>
      </div>

      <nav class="main-nav">
        <router-link v-for="item in navItems" :key="item.to" :to="item.to" class="nav-item">
          <span class="nav-mark">{{ item.mark }}</span>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="sidebar-footer">
        <div class="system-status">
          <span class="status-light"></span>
          <div>
            <strong>{{ isDemoMode ? '演示数据运行中' : '核心服务正常' }}</strong>
            <span>{{ isDemoMode ? '浏览器本地模拟' : 'JT/T 808 · 8686' }}</span>
          </div>
        </div>
        <div class="version">{{ isDemoMode ? 'BUILD 0.1.0 / STATIC DEMO' : 'BUILD 0.1.0 / DEMO' }}</div>
      </div>
    </aside>

    <div class="workspace">
      <header class="topbar">
        <div class="breadcrumb">
          <span class="breadcrumb-root">临港园区</span>
          <span class="slash">/</span>
          <span>车队安全监管平台</span>
        </div>
        <div class="topbar-right">
          <div class="clock-block">
            <span>{{ dateText }}</span>
            <strong>{{ timeText }}</strong>
          </div>
          <div class="account">
            <div class="avatar">{{ auth.displayName.slice(0, 1) }}</div>
            <div class="account-copy">
              <strong>{{ auth.displayName }}</strong>
              <span>{{ auth.roleLabel }} · {{ auth.tenantId }}</span>
            </div>
            <button class="text-button" @click="logout">退出</button>
          </div>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>
