export function useAction() {
  const pending = ref(false)
  const error = ref('')

  async function execute(action: () => Promise<unknown>) {
    if (pending.value) return false
    pending.value = true
    error.value = ''
    try {
      await action()
      return true
    } catch (cause) {
      error.value = getApiErrorMessage(cause)
      return false
    } finally {
      pending.value = false
    }
  }

  return { pending, error, execute }
}
