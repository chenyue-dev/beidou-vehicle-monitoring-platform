import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api, sessionKey } from '../api/client'
import type { Session } from '../types'

function loadSession(): Session | null {
  const raw = localStorage.getItem(sessionKey)
  if (!raw) return null
  try {
    const session = JSON.parse(raw) as Session
    return new Date(session.expiresAt).getTime() > Date.now() ? session : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const session = ref<Session | null>(loadSession())
  const authenticated = computed(() => Boolean(session.value))
  const displayName = computed(() => session.value?.displayName ?? '')
  const tenantId = computed(() => session.value?.tenantId ?? '')
  const roles = computed(() => session.value?.roles ?? [])
  const isAdmin = computed(() => roles.value.includes('FLEET_ADMIN'))
  const roleLabel = computed(() =>
    roles.value
      .map(
        (role) =>
          ({
            FLEET_ADMIN: '平台管理员',
            DISPATCHER: '调度员',
            SAFETY_OFFICER: '安全员',
          })[role] ?? role,
      )
      .join(' / '),
  )

  async function login(username: string, password: string) {
    const response = await api.login('demo-park', username, password)
    session.value = response
    localStorage.setItem(sessionKey, JSON.stringify(response))
  }

  function logout() {
    session.value = null
    localStorage.removeItem(sessionKey)
  }

  return { session, authenticated, displayName, tenantId, roles, isAdmin, roleLabel, login, logout }
})
