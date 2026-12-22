import type { CreateIssueInput, IssuePatch } from '~/types/issue'
import { statusSchema } from '~/schemas/workflow'
import { assigneesSchema, bulkEditResultSchema, createIssueSchema, issueResponseSchema, trashedIssueSchema } from '~/schemas/issue'

const allowedStatusesPath = (id: number) => `/issues/${id}/statuses`

function editBody(patch: IssuePatch) {
  return patch.assigneeUserId === null ? { ...patch, clearAssignee: true } : patch
}

export const issuesApi = {
  async bulkUpdate(projectId: number, issueIds: number[], patch: IssuePatch) {
    const response = await useNuxtApp().$api(`/projects/${projectId}/issues/bulk`, {
      method: 'PATCH', body: { issueIds, ...editBody(patch) },
    })
    return bulkEditResultSchema.parse(response)
  },
  async bulkRemove(projectId: number, issueIds: number[]) {
    await useNuxtApp().$api(`/projects/${projectId}/issues/bulk/trash`, {
      method: 'POST', body: { issueIds },
    })
  },
  useList(projectId: MaybeRefOrGetter<number>) {
    return useFetch(() => `/projects/${toValue(projectId)}/issues`, {
      $fetch: useNuxtApp().$api, server: false, transform: issueResponseSchema.array().parse, default: () => [],
    })
  },
  useTrash(projectId: number) {
    return useFetch(`/projects/${projectId}/issues/trash`, {
      $fetch: useNuxtApp().$api, server: false, transform: trashedIssueSchema.array().parse, default: () => [],
    })
  },
  restore(id: number, targetStatusId?: number) {
    return useNuxtApp().$api(`/issues/${id}/restore`, { method: 'POST', body: { targetStatusId } })
  },
  useAssignees(projectId: MaybeRefOrGetter<number>) {
    return useFetch(() => `/projects/${toValue(projectId)}/issues/assignees`, {
      $fetch: useNuxtApp().$api, server: false, transform: assigneesSchema.parse, default: () => [],
    })
  },
  useAllowedStatuses(issueId: () => number) {
    return useFetch(() => allowedStatusesPath(issueId()), {
      $fetch: useNuxtApp().$api, server: false, immediate: false, watch: false,
      default: () => [], transform: statusSchema.array().parse,
    })
  },
  async allowedStatuses(id: number) {
    const response = await useNuxtApp().$api(allowedStatusesPath(id))
    return statusSchema.array().parse(response)
  },
  async update(id: number, patch: IssuePatch) {
    return issueResponseSchema.parse(await useNuxtApp().$api(`/issues/${id}`, {
      method: 'PATCH',
      body: editBody(patch),
    }))
  },
  async changeStatus(id: number, targetStatusId: number) {
    return issueResponseSchema.parse(await useNuxtApp().$api(`/issues/${id}/status`, {
      method: 'PATCH', body: { targetStatusId },
    }))
  },
  async remove(id: number) {
    await useNuxtApp().$api(`/issues/${id}`, {
      method: 'DELETE',
    })
  },
  async create(values: CreateIssueInput) {
    const { projectId, ...body } = createIssueSchema.parse(values)
    const response = await useNuxtApp().$api(`/projects/${projectId}/issues`, {
      method: 'POST',
      body,
    })
    return issueResponseSchema.parse(response)
  },
}
