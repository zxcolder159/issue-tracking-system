import { workflowApi } from '~/services/workflow'
import { issuesApi } from '~/services/issues'
import type { CreateIssueInput, Issue } from '~/types/issue'

export function useIssues(projectId: MaybeRefOrGetter<number>) {
  const issuesRequest = issuesApi.useList(projectId)
  const assigneesRequest = issuesApi.useAssignees(projectId)
  const statusesRequest = workflowApi.useStatuses(projectId)
  const issues = issuesRequest.data
  const assignees = assigneesRequest.data
  const statuses = statusesRequest.data
  const { loading, error, refresh } = useRequestGroup(issuesRequest, assigneesRequest, statusesRequest)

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
    statuses.value = await workflowApi.reorderStatuses(toValue(projectId), statusIds)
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
