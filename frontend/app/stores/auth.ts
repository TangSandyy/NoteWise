import { defineStore } from 'pinia'

export interface NoteWiseUser {
  id: number
  username: string
}

export type AuthAction = 'login' | 'register'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null as NoteWiseUser | null,
    error: '',
    pending: null as AuthAction | null,
    returnTo: undefined as string | undefined
  }),
  getters: {
    signedIn: state => state.user !== null
  },
  actions: {
    login(next?: unknown) {
      return this.openKeycloak('login', next)
    },
    register(next?: unknown) {
      return this.openKeycloak('register', next)
    },
    // Run one sign-in or registration redirect at a time and report failures.
    async openKeycloak(action: AuthAction, next: unknown) {
      if (this.pending) {
        return
      }

      this.pending = action
      this.error = ''

      try {
        await useNuxtApp().$auth.start(action, next)
      } catch {
        this.error = 'Could not open Keycloak. Please try again.'
      } finally {
        this.pending = null
      }
    },
    endSession() {
      this.$reset()
      this.error = 'Your session has ended. Please sign in again.'
    }
  }
})
