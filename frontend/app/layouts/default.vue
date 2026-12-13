<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { mainNavigation } from '~/data/navigation'
import { useAuthStore } from '~/stores/auth'

const { $auth } = useNuxtApp()
const { user } = storeToRefs(useAuthStore())
const signingOut = ref(false)
const signOutError = ref('')

// Sign out through Keycloak and show an error if it fails.
async function signOut() {
  signingOut.value = true
  signOutError.value = ''
  try {
    await $auth.logout()
  } catch {
    signOutError.value = 'Abmelden fehlgeschlagen. Bitte versuche es erneut.'
  } finally {
    signingOut.value = false
  }
}
</script>

<template>
  <div
    class="min-h-dvh bg-workspace [&_h1]:font-sans [&_h2]:font-sans"
    lang="de"
  >
    <UHeader to="/dashboard">
      <template #title>
        NoteWise
      </template>

      <nav
        aria-label="Hauptnavigation"
        class="flex items-center gap-2"
      >
        <UButton
          v-for="item in mainNavigation"
          :key="item.to"
          :to="item.to"
          :icon="item.icon"
          color="neutral"
          variant="ghost"
        >
          {{ item.label }}
        </UButton>
      </nav>

      <template #right>
        <UColorModeButton aria-label="Farbschema wechseln" />
        <UAvatar
          v-if="user"
          :text="user.username.slice(0, 2).toUpperCase()"
          :alt="user.username"
          :title="user.username"
          size="sm"
        />
        <UButton
          icon="i-lucide-log-out"
          color="neutral"
          variant="ghost"
          aria-label="Abmelden"
          title="Abmelden"
          :loading="signingOut"
          @click="signOut"
        />
      </template>

      <template #body>
        <nav
          aria-label="Mobile Hauptnavigation"
          class="grid gap-2"
        >
          <UButton
            v-for="item in mainNavigation"
            :key="item.to"
            :to="item.to"
            :icon="item.icon"
            color="neutral"
            variant="ghost"
            class="justify-start"
          >
            {{ item.label }}
          </UButton>
        </nav>
      </template>
    </UHeader>

    <UMain class="min-h-[calc(100dvh-4.125rem)]">
      <p
        v-if="signOutError"
        class="px-4 py-2 text-sm text-error"
        role="alert"
      >
        {{ signOutError }}
      </p>
      <slot />
    </UMain>
  </div>
</template>
