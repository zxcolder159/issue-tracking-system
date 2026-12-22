import { deletionPreviewSchema, statusSchema, workflowSchema } from '~/schemas/workflow'
import type { ProjectRole } from '~/types/project'
import type { CreateStatusInput, CreateTransitionInput } from '~/types/workflow'

export const workflowApi = {
  useDeletionPreview(projectId: number, statusId: number) {
    return useFetch(`/projects/${projectId}/statuses/${statusId}/delete-preview`, {
      $fetch: useNuxtApp().$api, server: false, transform: deletionPreviewSchema.parse,
    })
  },
  useWorkflow(projectId: () => number) {
    return useFetch(() => `/projects/${projectId()}/lifecycle`, {
      $fetch: useNuxtApp().$api, server: false, transform: workflowSchema.parse,
    })
  },
  useStatuses(projectId: MaybeRefOrGetter<number>) {
    return useFetch(() => `/projects/${toValue(projectId)}/statuses`, {
      $fetch: useNuxtApp().$api, server: false, transform: statusSchema.array().parse, default: () => [],
    })
  },
  async reorderStatuses(projectId: number, statusIds: number[]) {
    const response = await useNuxtApp().$api(`/projects/${projectId}/statuses/order`, {
      method: 'PUT', body: { statusIds },
    })
    return statusSchema.array().parse(response)
  },
  createStatus(projectId: number, input: CreateStatusInput) {
    return useNuxtApp().$api(`/projects/${projectId}/statuses`, { method: 'POST', body: input })
  },
  renameStatus(projectId: number, statusId: number, name: string) {
    return useNuxtApp().$api(`/projects/${projectId}/statuses/${statusId}`, { method: 'PUT', body: { name } })
  },
  deleteStatus(projectId: number, statusId: number, targetStatusId?: number) {
    return useNuxtApp().$api(`/projects/${projectId}/statuses/${statusId}`, {
      method: 'DELETE', query: { migrationTargetId: targetStatusId },
    })
  },
  createTransition(projectId: number, input: CreateTransitionInput) {
    return useNuxtApp().$api(`/projects/${projectId}/transitions`, { method: 'POST', body: input })
  },
  updateTransition(projectId: number, transitionId: number, allowedRoles: ProjectRole[]) {
    return useNuxtApp().$api(`/projects/${projectId}/transitions/${transitionId}`, {
      method: 'PUT', body: { allowedRoles },
    })
  },
  deleteTransition(projectId: number, transitionId: number) {
    return useNuxtApp().$api(`/projects/${projectId}/transitions/${transitionId}`, { method: 'DELETE' })
  },
}
