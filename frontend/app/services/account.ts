import { accountSchema, accountSummarySchema } from '~/schemas/account'
import type { LoginInput, RegistrationInput } from '~/types/account'

export const accountApi = {
  async current() {
    const response = import.meta.server
      ? await useRequestFetch()('/api/auth/me')
      : await useNuxtApp().$api('/auth/me')
    return accountSchema.parse(response)
  },
  async login(input: LoginInput) {
    return accountSchema.parse(await useNuxtApp().$api('/auth/login', { method: 'POST', body: input }))
  },
  async register(input: RegistrationInput) {
    return accountSchema.parse(await useNuxtApp().$api('/auth/register', { method: 'POST', body: input }))
  },
  logout() {
    return useNuxtApp().$api('/auth/logout', { method: 'POST' })
  },
  async search(query: string, projectId: number | undefined, signal: AbortSignal) {
    const path = projectId ? `/projects/${projectId}/member-candidates` : '/users'
    const response = await useNuxtApp().$api(path, { query: { q: query }, signal })
    return accountSummarySchema.array().parse(response)
  },
}
