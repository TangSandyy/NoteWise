import { useAuthStore } from '~/stores/auth'

export default defineNuxtRouteMiddleware((to) => {
  if (import.meta.server || !to.matched.length) {
    return
  }

  const auth = useAuthStore(usePinia())

  if (to.meta.guestOnly) {
    if (auth.signedIn) {
      return navigateTo(auth.returnTo ?? '/dashboard', { replace: true })
    }
  } else if (!auth.signedIn) {
    return navigateTo({ path: '/not-logged-in', query: { next: to.fullPath } }, { replace: true })
  }
})
