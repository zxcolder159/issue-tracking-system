import { accountSchema } from '~/schemas/project'
import type { Account } from '~/types/project'
import { FetchError } from 'ofetch'

export function useAuth() {
  const currentUser = useState<Account | null>('account', () => null)
  const sessionLoaded = useState('session-loaded', () => false)
  const { $api } = useNuxtApp()

  async function loadCurrentUser() {
    try {
      const response = import.meta.server ? await useRequestFetch()('/api/auth/me') : await $api('/auth/me')
      currentUser.value = accountSchema.parse(response)
      sessionLoaded.value = true
    } catch (error) {
      if (!(error instanceof FetchError) || error.statusCode !== 401) throw error
      currentUser.value = null
      sessionLoaded.value = true
    }
  }

  async function login(input: { email: string; password: string }) {
    currentUser.value = accountSchema.parse(await $api('/auth/login', { method: 'POST', body: input }))
    sessionLoaded.value = true
  }

  async function register(input: { name: string; email: string; password: string }) {
    await $api('/auth/register', { method: 'POST', body: input })
    await login({ email: input.email, password: input.password })
  }

  async function logout() {
    await $api('/auth/logout', { method: 'POST' })
    currentUser.value = null
    clearNuxtData()
    await navigateTo('/login')
  }

  return { currentUser, sessionLoaded, loadCurrentUser, login, register, logout, isAdmin: computed(() => currentUser.value?.systemRole === 'ADMIN') }
}
