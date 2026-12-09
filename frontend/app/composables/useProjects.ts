import { projectSchema } from '~/schemas/project'

export function useProjects() {
  const { $api } = useNuxtApp()
  const { currentUser } = useAuth()
  const createProjectOpen = useState('create-project-open', () => false)
  const lastProjectId = useCookie<number | null>(`last-project-${currentUser.value?.id}`, {
    sameSite: 'lax', maxAge: 60 * 60 * 24 * 365,
  })
  const { data: projects, status, error, refresh } = useFetch('/projects', {
    key: 'projects', $fetch: $api, server: false, transform: projectSchema.array().parse, default: () => [],
  })

  return { projects, lastProjectId, createProjectOpen, status, error, refresh }
}
