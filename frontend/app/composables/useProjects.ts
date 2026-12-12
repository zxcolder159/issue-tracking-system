import { projectsApi } from '~/services/projects'

export function useProjects() {
  const { currentUser } = useAuth()
  const createProjectOpen = useState('create-project-open', () => false)
  const lastProjectId = useCookie<number | null>(`last-project-${currentUser.value?.id}`, {
    sameSite: 'lax', maxAge: 60 * 60 * 24 * 365,
  })
  const { data: projects, status, error, refresh } = projectsApi.useList()

  return { projects, lastProjectId, createProjectOpen, status, error, refresh }
}
