export default defineEventHandler(event => {
  const { backend } = useRuntimeConfig(event)
  const path = getRouterParam(event, 'path') ?? ''
  const query = getRequestURL(event).search
  const headers: Record<string, string> = { accept: 'application/json' }
  if (import.meta.dev && path !== 'csrf' && !path.startsWith('auth/') && !getRequestHeader(event, 'authorization')
      && backend.email && backend.password) {
    const credentials = new TextEncoder().encode(`${backend.email}:${backend.password}`)
    headers.authorization = `Basic ${btoa(String.fromCharCode(...credentials))}`
  }
  return proxyRequest(event, `${backend.baseURL}/api/${path}${query}`, {
    headers,
  })
})
