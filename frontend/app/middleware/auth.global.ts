export default defineNuxtRouteMiddleware(async to => {
  const { currentUser, sessionLoaded, loadCurrentUser } = useAuth()
  const isPublicPage = ['/login', '/register'].includes(to.path)
  if (!sessionLoaded.value) {
    try {
      await loadCurrentUser()
    } catch {
      if (!isPublicPage) return navigateTo('/login')
    }
  }
  if (!currentUser.value && !isPublicPage) return navigateTo({ path: '/login', query: { redirect: to.fullPath } })
  if (currentUser.value && isPublicPage) return navigateTo('/')
})
