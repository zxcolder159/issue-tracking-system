import { issuesApi } from '~/services/issues'
import type { CreateIssueInput, Issue } from '~/types/issue'
import { assigneesSchema, issueResponseSchema } from '~/schemas/issue'
import { statusSchema } from '~/schemas/project'

export function useIssues(projectId: MaybeRefOrGetter<number>) {
  const { $api } = useNuxtApp()
  const issuesRequest = useFetch(() => `/projects/${toValue(projectId)}/issues`, {
    $fetch: $api, server: false, transform: issueResponseSchema.array().parse, default: () => [],
  })
  const assigneesRequest = useFetch(() => `/projects/${toValue(projectId)}/issues/assignees`, {
    $fetch: $api, server: false, transform: assigneesSchema.parse, default: () => [],
  })
  const statusesRequest = useFetch(() => `/projects/${toValue(projectId)}/statuses`, {
    $fetch: $api, server: false, transform: statusSchema.array().parse, default: () => [],
  })
  const issues = issuesRequest.data
  const assignees = assigneesRequest.data
  const statuses = statusesRequest.data
  const requests = [issuesRequest, assigneesRequest, statusesRequest]
  const loading = computed(() => requests.some(request => ['idle', 'pending'].includes(request.status.value)))
  const requestError = computed(() => requests.find(request => request.error.value)?.error.value)
  const error = computed(() => requestError.value ? getApiErrorMessage(requestError.value) : '')
  const refresh = () => Promise.all(requests.map(request => request.refresh()))

  async function create(input: CreateIssueInput) {
    const issue = await issuesApi.create(input)
    if (issue.projectId === toValue(projectId)) {
      issues.value = [issue, ...issues.value]
    }
    return issue
  }

  function replace(issue: Issue) {
    issues.value = issues.value.map(item => item.id === issue.id ? issue : item)
  }

  async function update(id: number, input: CreateIssueInput) {
    replace(await issuesApi.update(id, input))
  }

  async function changeStatus(id: number, targetStatusId: number) {
    replace(await issuesApi.changeStatus(id, targetStatusId))
  }

  async function reorderStatuses(statusIds: number[]) {
    const response = await $api(`/projects/${toValue(projectId)}/statuses/order`, {
      method: 'PUT', body: { statusIds },
    })
    statuses.value = statusSchema.array().parse(response)
  }

  async function remove(id: number) {
    await issuesApi.remove(id)
    issues.value = issues.value.filter(issue => issue.id !== id)
  }

  return {
    issues, assignees, statuses,
    loading, error, refresh, create, update, changeStatus, remove, reorderStatuses,
    allowedStatuses: issuesApi.allowedStatuses,
  }
}
