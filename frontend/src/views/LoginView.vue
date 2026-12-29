<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { isDemoMode } from '../config'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({
  username: 'admin',
  password: '',
})

async function submit() {
  if (!form.password) {
    ElMessage.warning('请输入演示密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch (exception) {
    ElMessage.error(exception instanceof Error ? exception.message : '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-grid"></div>
    <div class="login-glow"></div>
    <section class="login-story">
      <div class="story-kicker"><span></span>BEIDOU / FLEET INTELLIGENCE</div>
      <h1>车队风险，<br /><em>一图看清。</em></h1>
      <p>
        面向园区和中小运输企业，把北斗终端数据、平台规则与人工处置
        连成可追溯的安全工作闭环。
      </p>
        <div class="story-stats">
          <div><strong>808</strong><span>协议接入</span></div>
          <div><strong>RBAC</strong><span>角色权限</span></div>
          <div><strong>AUDIT</strong><span>操作留痕</span></div>
        </div>
    </section>

    <section class="login-panel">
      <div class="login-panel-top">
        <div class="mini-brand">
          <span class="mini-orbit"></span>
          <span>北斗智联</span>
        </div>
        <span>SECURE ACCESS</span>
      </div>
      <div class="login-form-wrap">
        <div class="eyebrow">COMMAND CENTER</div>
        <h2>进入监管平台</h2>
        <p class="login-intro">
          使用演示租户登录，体验实时车辆监管能力。
          <template v-if="isDemoMode">当前为在线前端演示，数据在浏览器内模拟。</template>
        </p>
        <form @submit.prevent="submit">
          <label>
            <span>租户</span>
            <div class="readonly-field">demo-park <i>已锁定</i></div>
          </label>
          <label>
            <span>用户名</span>
            <el-input v-model="form.username" size="large" autocomplete="username" />
          </label>
          <label>
            <span>密码</span>
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              show-password
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </label>
          <button class="primary-button login-submit" type="submit" :disabled="loading">
            {{ loading ? '正在建立安全会话…' : '登录指挥中心' }}
            <span>→</span>
          </button>
        </form>
        <div class="demo-hint">
          <span>DEMO</span>
          管理员 <b>admin</b> · 安全员 <b>safety</b> · 密码 <b>demo123</b>
        </div>
      </div>
      <div class="login-footer">
        <span>BEIDOU FLEET OS / 2026</span>
        <span>JWT · RBAC · AUDIT</span>
      </div>
    </section>
  </div>
</template>
