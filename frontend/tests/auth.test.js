import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '~/stores/auth'

const keycloak = vi.hoisted(() => ({
  init: vi.fn(),
  login: vi.fn(),
  register: vi.fn()
}))

vi.mock('keycloak-js', () => ({
  ['default']: class {
    constructor() {
      Object.assign(this, keycloak, { token: 'test-access-token' })
    }
  }
}))

const origin = 'http://localhost:3000'
const next = '/courses/service-engineering/flashcards'
const callback = '?code=test-code&state=test-state'
const user = { id: 1, username: 'test-student' }

// Start the auth plugin with stubbed browser state, routing, and profile requests.
async function loadAuth({ search = '', session = new Map(), fetchProfile = vi.fn() } = {}) {
  const pinia = createPinia()
  const hook = vi.fn()
  const replace = vi.fn()
  vi.stubGlobal('defineNuxtPlugin', plugin => plugin)
  vi.stubGlobal('useRuntimeConfig', () => ({
    app: { baseURL: '/' },
    public: {
      apiBaseUrl: 'http://localhost:8080',
      keycloakUrl: 'http://localhost:8180',
      keycloakRealm: 'notewise',
      keycloakClientId: 'notewise-frontend'
    }
  }))
  vi.stubGlobal('useRouter', () => ({
    currentRoute: { value: { matched: [{}], meta: { guestOnly: true } } },
    resolve: path => ({ fullPath: path, matched: path === next ? [{}] : [], meta: {} }),
    replace
  }))
  vi.stubGlobal('window', {
    location: { origin, search },
    addEventListener: vi.fn()
  })
  vi.stubGlobal('sessionStorage', {
    getItem: key => session.get(key) ?? null,
    setItem: (key, value) => session.set(key, value),
    removeItem: key => session.delete(key)
  })
  vi.stubGlobal('$fetch', fetchProfile)

  const { default: plugin } = await import('~/plugins/auth.client')
  const { provide } = await plugin.setup({ $pinia: pinia, hook })
  vi.stubGlobal('useNuxtApp', () => ({ $auth: provide.auth }))
  return { api: provide.auth, auth: useAuthStore(pinia), session, hook, replace }
}

beforeEach(() => {
  keycloak.init.mockResolvedValue(false)
})

describe.each(['login', 'register'])('Keycloak %s', (action) => {
  const otherAction = action === 'login' ? 'register' : 'login'

  it('opens the hosted flow and loads the account after a successful callback', async () => {
    const { auth, session } = await loadAuth()
    const redirect = Promise.withResolvers()
    keycloak[action].mockReturnValueOnce(redirect.promise)

    const attempt = auth[action](next)
    expect(auth.pending).toBe(action)
    expect(auth.signedIn).toBe(false)
    expect(keycloak[action]).toHaveBeenCalledTimes(1)

    await auth[otherAction](next)
    expect(keycloak[otherAction]).not.toHaveBeenCalled()
    redirect.resolve(undefined)
    await attempt

    const fetchProfile = vi.fn().mockResolvedValue(user)
    keycloak.init.mockResolvedValueOnce(true)
    const { auth: signedIn } = await loadAuth({ search: callback, session, fetchProfile })

    expect(fetchProfile).toHaveBeenCalledWith('/api/users/me', expect.objectContaining({
      headers: { Authorization: 'Bearer test-access-token' }
    }))
    expect(signedIn.user).toEqual(user)
    expect(signedIn.signedIn).toBe(true)
    expect(signedIn.returnTo).toBe(next)
    expect(signedIn.error).toBe('')
    expect(session.size).toBe(0)
  })

  it('shows a redirect error and allows a retry', async () => {
    const { auth } = await loadAuth()
    keycloak[action].mockRejectedValueOnce(new Error('Redirect unavailable'))

    await auth[action](next)

    expect(auth.error).toBe('Could not open Keycloak. Please try again.')
    expect(auth.pending).toBeNull()
    expect(auth.signedIn).toBe(false)

    keycloak[action].mockResolvedValueOnce(undefined)
    await auth[action](next)

    expect(keycloak[action]).toHaveBeenCalledTimes(2)
    expect(auth.error).toBe('')
  })
})

describe('Keycloak callback', () => {
  it('forwards authenticated multipart request options to the API', async () => {
    keycloak.init.mockResolvedValueOnce(true)
    const fetchApi = vi.fn().mockResolvedValue(user)
    const { api } = await loadAuth({ search: callback, fetchProfile: fetchApi })
    const formData = new FormData()
    formData.append('file', new File(['PDF content'], 'lecture.pdf', { type: 'application/pdf' }))

    await api.fetch('/api/courses/42/documents', { method: 'POST', body: formData })

    expect(fetchApi).toHaveBeenLastCalledWith('/api/courses/42/documents', expect.objectContaining({
      baseURL: 'http://localhost:8080',
      method: 'POST',
      body: formData,
      headers: expect.objectContaining({ Authorization: expect.any(String) }),
      timeout: 8000,
      retry: 0
    }))
    expect(fetchApi.mock.calls.at(-1)[1].headers.Authorization)
      .toBe(fetchApi.mock.calls[0][1].headers.Authorization)
  })

  it('honors a longer flashcard generation timeout and keeps automatic retries disabled', async () => {
    const fetchApi = vi.fn().mockResolvedValue([])
    const { api } = await loadAuth({ fetchProfile: fetchApi })
    const path = '/api/courses/42/documents/8/flashcards'

    await api.fetch(path, { method: 'POST', timeout: 120_000 })

    expect(fetchApi).toHaveBeenCalledWith(path, expect.objectContaining({
      method: 'POST',
      headers: { Authorization: 'Bearer test-access-token' },
      timeout: 120_000,
      retry: 0
    }))
  })

  it('keeps the user signed out when authentication fails', async () => {
    const { auth, session } = await loadAuth()
    await auth.login(next)
    keycloak.init.mockRejectedValueOnce(new Error('Authentication unsuccessful'))
    const fetchProfile = vi.fn()
    const result = await loadAuth({ search: '?error=access_denied&state=test-state', session, fetchProfile })

    expect(result.auth.signedIn).toBe(false)
    expect(result.auth.error).toBe('Keycloak could not complete authentication. Please try again.')
    expect(fetchProfile).not.toHaveBeenCalled()
    expect(result.hook).toHaveBeenCalledWith('app:created', expect.any(Function))
    await result.hook.mock.calls[0][1]()
    expect(result.replace).toHaveBeenCalledWith({ path: '/not-logged-in', query: { next } })
  })

  it('reports an error when the authenticated account cannot be loaded', async () => {
    keycloak.init.mockResolvedValueOnce(true)
    const fetchProfile = vi.fn().mockRejectedValue(new Error('API unavailable'))
    const { auth } = await loadAuth({ search: callback, fetchProfile })

    expect(fetchProfile).toHaveBeenCalledTimes(1)
    expect(auth.signedIn).toBe(false)
    expect(auth.error).toBe('NoteWise could not load your account. Please try signing in again.')
  })
})
