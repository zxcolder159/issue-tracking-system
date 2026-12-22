export default defineEventHandler(event => {
  const { backend } = useRuntimeConfig(event)
  const path = getRouterParam(event, 'path') ?? ''
  const query = getRequestURL(event).search
  const url = `${backend.baseURL}/api/${path}${query}`
  if (event.method === 'GET' && /^projects\/\d+\/events$/.test(path)) {
    const controller = new AbortController()
    event.node.res.once('close', () => controller.abort())
    return fetch(url, {
      headers: { accept: 'text/event-stream', cookie: getHeader(event, 'cookie') ?? '' },
      signal: controller.signal,
    })
  }
  return proxyRequest(event, url, {
    headers: { accept: 'application/json' },
    onResponse(event) {
      removeResponseHeader(event, 'www-authenticate')
    },
  })
})
