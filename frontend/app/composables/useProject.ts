import { membershipSchema, projectSchema } from '~/schemas/project'
import type { Issue } from '~/types/issue'

export function useProject(projectId: number) {
  const { $api } = useNuxtApp()
  const { currentUser, isAdmin } = useAuth()
  const projectRequest = useFetch(`/projects/${projectId}`, {
    $fetch: $api, server: false, transform: projectSchema.parse,
  })
  const membersRequest = useFetch(`/projects/${projectId}/members`, {
    $fetch: $api, server: false, transform: membershipSchema.array().parse,
  })
  const project = projectRequest.data
  const members = membersRequest.data
  const error = computed(() => projectRequest.error.value ?? membersRequest.error.value)
  const refresh = () => Promise.all([projectRequest.refresh(), membersRequest.refresh()])
  const currentMembership = computed(() => members.value?.find(member => member.user.id === currentUser.value?.id))
  const canManage = computed(() => isAdmin.value || currentMembership.value?.role === 'PROJECT_LEAD')
  const canCreateIssue = computed(() => !!currentMembership.value)

  function canEditIssue(issue: Issue) {
    return canManage.value || issue.authorUserId === currentUser.value?.id
  }

  return { project, members, error, refresh, currentMembership, canManage, canCreateIssue, canEditIssue }
}
