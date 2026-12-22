import type { AsyncData } from '#app'

type RequestState = Pick<AsyncData<unknown, unknown>, 'status' | 'error' | 'refresh'>

export function useRequestGroup(...requests: RequestState[]) {
  const loading = computed(() => requests.some(({ status }) => status.value === 'idle' || status.value === 'pending'))
  const error = computed(() => requests.find(request => request.error.value)?.error.value)
  const refresh = () => Promise.all(requests.map(request => request.refresh()))

  return { loading, error, refresh }
}
