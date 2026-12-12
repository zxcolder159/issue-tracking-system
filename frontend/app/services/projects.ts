import { membershipSchema, projectSchema } from '~/schemas/project'
import type { CreateProjectInput, ProjectInput, ProjectRole } from '~/types/project'

export const projectsApi = {
  useList() {
    return useFetch('/projects', {
      key: 'projects', $fetch: useNuxtApp().$api, server: false, transform: projectSchema.array().parse, default: () => [],
    })
  },
  useProject(id: number) {
    return useFetch(`/projects/${id}`, {
      $fetch: useNuxtApp().$api, server: false, transform: projectSchema.parse,
    })
  },
  useMembers(id: number) {
    return useFetch(`/projects/${id}/members`, {
      $fetch: useNuxtApp().$api, server: false, transform: membershipSchema.array().parse,
    })
  },
  async create(input: CreateProjectInput) {
    return projectSchema.parse(await useNuxtApp().$api('/projects', { method: 'POST', body: input }))
  },
  update(id: number, input: ProjectInput) {
    return useNuxtApp().$api(`/projects/${id}`, { method: 'PUT', body: input })
  },
  remove(id: number) {
    return useNuxtApp().$api(`/projects/${id}`, { method: 'DELETE' })
  },
  addMember(id: number, userId: number, role: ProjectRole) {
    return useNuxtApp().$api(`/projects/${id}/members`, { method: 'POST', body: { userId, role } })
  },
  changeRole(id: number, memberId: number, role: ProjectRole) {
    return useNuxtApp().$api(`/projects/${id}/members/${memberId}`, { method: 'PUT', body: { role } })
  },
  removeMember(id: number, memberId: number) {
    return useNuxtApp().$api(`/projects/${id}/members/${memberId}`, { method: 'DELETE' })
  },
}
