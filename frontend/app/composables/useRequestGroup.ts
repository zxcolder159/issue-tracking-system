import type { AsyncData } from '#app'

type RequestState = Pick<AsyncData<unknown, unknown>, 'status' | 'error' | 'refresh'>

export function useRequestGroup(...requests: RequestState[]) {
  const initialLoading = ref(true)
  watchEffect(() => {
    if (requests.every(({ status }) => status.value === 'success' || status.value === 'error')) initialLoading.value = false
  })
  const error = computed(() => requests.find(request => request.error.value)?.error.value)
  const refresh = () => Promise.all(requests.map(request => request.refresh()))

  return { initialLoading, error, refresh }
}
