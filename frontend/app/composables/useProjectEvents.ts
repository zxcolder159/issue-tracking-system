const issueEvents = [
  'ISSUE_CREATED', 'ISSUE_UPDATED', 'ISSUE_STATUS_CHANGED', 'ISSUE_TRASHED',
  'ISSUE_RESTORED', 'ISSUES_BULK_UPDATED', 'ISSUES_BULK_TRASHED',
]

export function useProjectEvents(projectId: MaybeRefOrGetter<number>, refreshIssues: () => void, refreshAll: () => void) {
  const disconnected = ref(false)

  onMounted(() => {
    watch(() => toValue(projectId), (id, _, onCleanup) => {
      const stream = new EventSource(`/api/projects/${id}/events`)
      stream.onerror = () => { disconnected.value = true }
      stream.addEventListener('connected', () => {
        disconnected.value = false
        refreshAll()
      })
      stream.addEventListener('LIFECYCLE_UPDATED', refreshAll)
      for (const event of issueEvents) stream.addEventListener(event, refreshIssues)
      onCleanup(() => stream.close())
    }, { immediate: true })
  })

  return disconnected
}
