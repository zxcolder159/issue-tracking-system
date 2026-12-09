import type { CreateIssueInput } from '~/types/issue'
import { statusSchema } from '~/schemas/project'
import { createIssueSchema, issueResponseSchema } from '~/schemas/issue'

export const issuesApi = {
  async allowedStatuses(id: number) {
    const response = await useNuxtApp().$api(`/issues/${id}/statuses`)
    return statusSchema.array().parse(response)
  },
  async update(id: number, input: CreateIssueInput) {
    const { projectId, ...body } = createIssueSchema.parse(input)
    return issueResponseSchema.parse(await useNuxtApp().$api(`/issues/${id}`, {
      method: 'PATCH',
      body: { ...body, clearAssignee: body.assigneeUserId === null },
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
