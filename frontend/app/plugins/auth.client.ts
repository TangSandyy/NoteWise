import Keycloak from 'keycloak-js'
import { useAuthStore, type AuthAction, type NoteWiseUser } from '~/stores/auth'

export default defineNuxtPlugin({
  name: 'notewise-auth',
  dependsOn: ['nuxt:router', 'pinia'],
  async setup(nuxtApp) {
    const config = useRuntimeConfig()
    const router = useRouter()
    const auth = useAuthStore(nuxtApp.$pinia)
    const redirectUri = new URL(config.app.baseURL, window.location.origin).href
    const keycloak = new Keycloak({
      url: config.public.keycloakUrl,
      realm: config.public.keycloakRealm,
      clientId: config.public.keycloakClientId
    })
    const returnKey = 'notewise:auth-return'
    const params = new URLSearchParams(window.location.search)
    const isCallback = params.has('state') && (params.has('code') || params.has('error'))
    const initialRoute = router.currentRoute.value
    const checkSession = !isCallback && initialRoute.matched.length > 0 && !initialRoute.meta.guestOnly

    // Accept only local routes that exist and can be visited after sign-in.
    function destination(path: unknown) {
      if (typeof path === 'string' && path.startsWith('/') && !path.startsWith('//')) {
        const route = router.resolve(path)
        if (route.matched.length && !route.meta.guestOnly) {
          return route.fullPath
        }
      }
    }

    // Save the return route before opening Keycloak for sign-in or registration.
    function start(action: AuthAction, next: unknown) {
      const path = destination(next)
      if (path) {
        sessionStorage.setItem(returnKey, path)
      } else {
        sessionStorage.removeItem(returnKey)
      }

      return action === 'login' ? keycloak.login() : keycloak.register()
    }

    // Send a request to the NoteWise API with the current Keycloak token.
    function apiFetch<T>(path: string, options: Parameters<typeof $fetch>[1] = {}) {
      if (!keycloak.token) {
        return Promise.reject(new Error('Authentication required'))
      }

      return $fetch<T>(path, {
        ...options,
        baseURL: config.public.apiBaseUrl,
        headers: { Authorization: `Bearer ${keycloak.token}` },
        timeout: options.timeout ?? 8000,
        retry: 0
      })
    }

    keycloak.onAuthLogout = () => {
      if (auth.signedIn) {
        auth.endSession()
        void router.replace({ path: '/not-logged-in', query: { next: router.currentRoute.value.fullPath } })
      }
    }

    // Refresh expired tokens and clear the session if refresh fails.
    keycloak.onTokenExpired = async () => {
      try {
        await keycloak.updateToken(30)
      } catch {
        await keycloak.clearToken()
      }
    }

    try {
      if (isCallback) {
        auth.returnTo = destination(sessionStorage.getItem(returnKey))
        sessionStorage.removeItem(returnKey)
      } else if (checkSession) {
        sessionStorage.setItem(returnKey, initialRoute.fullPath)
      }

      const signedIn = await keycloak.init({
        onLoad: checkSession ? 'check-sso' : undefined,
        // Nuxt uses the fragment for its routes.
        responseMode: 'query',
        pkceMethod: 'S256',
        checkLoginIframe: false,
        redirectUri
      })

      if (signedIn && keycloak.token) {
        try {
          auth.user = await apiFetch<NoteWiseUser>('/api/users/me')
        } catch {
          auth.error = 'NoteWise could not load your account. Please try signing in again.'
        }
      }
    } catch {
      auth.error = 'Keycloak could not complete authentication. Please try again.'
    }

    // Keycloak returns to the app root even when a session check finds no active session.
    if (auth.returnTo && !auth.signedIn) {
      const next = auth.returnTo
      nuxtApp.hook('app:created', async () => {
        await router.replace({ path: '/not-logged-in', query: { next } })
      })
    }

    // Recheck authentication if a browser restores a pre-redirect page from history.
    window.addEventListener('pageshow', (event) => {
      if (event.persisted) {
        window.location.reload()
      }
    })

    return {
      provide: {
        auth: {
          start,
          logout: () => keycloak.logout({ redirectUri }),
          fetch: apiFetch
        }
      }
    }
  }
})
