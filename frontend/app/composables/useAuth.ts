import { accountApi } from '~/services/account'
import type { Account, LoginInput, RegistrationInput } from '~/types/account'
import { FetchError } from 'ofetch'

export function useAuth() {
  const currentUser = useState<Account | null>('account', () => null)
  const sessionLoaded = useState('session-loaded', () => false)

  async function loadCurrentUser() {
    try {
      currentUser.value = await accountApi.current()
      sessionLoaded.value = true
    } catch (error) {
      if (!(error instanceof FetchError) || error.statusCode !== 401) throw error
      currentUser.value = null
      sessionLoaded.value = true
    }
  }

  async function login(input: LoginInput) {
    currentUser.value = await accountApi.login(input)
    sessionLoaded.value = true
  }

  async function register(input: RegistrationInput) {
    await accountApi.register(input)
    await login({ email: input.email, password: input.password })
  }

  async function logout() {
    await accountApi.logout()
    currentUser.value = null
    clearNuxtData()
    await navigateTo('/login')
  }

  return { currentUser, sessionLoaded, loadCurrentUser, login, register, logout, isAdmin: computed(() => currentUser.value?.systemRole === 'ADMIN') }
}
