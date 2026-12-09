export default defineEventHandler(event => {
  const { backend } = useRuntimeConfig(event)
  const path = getRouterParam(event, 'path') ?? ''
  const query = getRequestURL(event).search
  return proxyRequest(event, `${backend.baseURL}/api/${path}${query}`, {
    headers: { accept: 'application/json' },
    onResponse(event) {
      removeResponseHeader(event, 'www-authenticate')
    },
  })
})
