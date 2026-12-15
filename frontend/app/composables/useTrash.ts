import { issuesApi } from '~/services/issues'
import { workflowApi } from '~/services/workflow'

export function useTrash(projectId: number) {
  const trash = issuesApi.useTrash(projectId)
  const statuses = workflowApi.useStatuses(projectId)
  const search = ref('')
  const { loading, error, refresh } = useRequestGroup(trash, statuses)
  const issues = computed(() => {
    const title = search.value.trim().toLowerCase()
    return trash.data.value.filter(issue => issue.title.toLowerCase().includes(title))
  })

  async function restore(id: number, targetStatusId?: number) {
    await issuesApi.restore(id, targetStatusId)
    trash.data.value = trash.data.value.filter(issue => issue.id !== id)
  }

  return { issues, statuses: statuses.data, search, restore, loading, error, refresh }
}
