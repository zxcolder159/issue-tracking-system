import type { Account } from '~/types/project'

export default defineNuxtPlugin(nuxtApp => {
  const currentUser = useState<Account | null>('account', () => null)
  let csrfTokenRequest: Promise<{ headerName: string; token: string }> | undefined
  const api = $fetch.create({
    baseURL: '/api',
    credentials: 'same-origin',
    retry: 0,
    async onRequest({ options }) {
      if (['GET', 'HEAD', 'OPTIONS'].includes(options.method ?? 'GET')) return
      csrfTokenRequest ??= $fetch('/api/csrf', { credentials: 'same-origin', retry: 0 })
      try {
        const csrfToken = await csrfTokenRequest
        options.headers.set(csrfToken.headerName, csrfToken.token)
      } catch (error) {
        csrfTokenRequest = undefined
        throw error
      }
    },
    onResponse({ request, response }) {
      if (String(request).endsWith('/auth/login') || String(request).endsWith('/auth/logout') || response.status === 403) {
        csrfTokenRequest = undefined
      }
    },
    async onResponseError({ request, response }) {
      if (response.status !== 401) return
      currentUser.value = null
      csrfTokenRequest = undefined
      if (!String(request).includes('/auth/')) {
        await nuxtApp.runWithContext(() => navigateTo('/login'))
      }
    },
  })
  return { provide: { api } }
})
