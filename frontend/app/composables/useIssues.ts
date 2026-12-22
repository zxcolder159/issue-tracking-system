import { workflowApi } from '~/services/workflow'
import { issuesApi } from '~/services/issues'
import type { CreateIssueInput, Issue, IssuePatch } from '~/types/issue'

export function useIssues(projectId: MaybeRefOrGetter<number>) {
  const issuesRequest = issuesApi.useList(projectId)
  const assigneesRequest = issuesApi.useAssignees(projectId)
  const statusesRequest = workflowApi.useStatuses(projectId)
  const issues = issuesRequest.data
  const assignees = assigneesRequest.data
  const statuses = statusesRequest.data
  const { initialLoading, error, refresh } = useRequestGroup(issuesRequest, assigneesRequest, statusesRequest)

  const disconnected = useProjectEvents(projectId, () => issuesRequest.refresh(), refresh)

  async function bulkUpdate(ids: number[], patch: IssuePatch) {
    const { updated, skippedIssueIds } = await issuesApi.bulkUpdate(toValue(projectId), ids, patch)
    const changes = new Map(updated.map(issue => [issue.id, issue]))
    issues.value = issues.value.map(issue => changes.get(issue.id) ?? issue)
    return skippedIssueIds
  }

  async function bulkRemove(ids: number[]) {
    await issuesApi.bulkRemove(toValue(projectId), ids)
    const removed = new Set(ids)
    issues.value = issues.value.filter(issue => !removed.has(issue.id))
  }

  async function create(input: CreateIssueInput) {
    const issue = await issuesApi.create(input)
    if (issue.projectId === toValue(projectId) && !issues.value.some(item => item.id === issue.id)) {
      issues.value = [issue, ...issues.value]
    }
    return issue
  }

  function replace(issue: Issue) {
    issues.value = issues.value.map(item => item.id === issue.id ? issue : item)
  }

  async function update(id: number, input: IssuePatch) {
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
    initialLoading, error, disconnected, refresh, create, update, changeStatus, remove, reorderStatuses,
    bulkUpdate, bulkRemove,
    allowedStatuses: issuesApi.allowedStatuses,
  }
}
