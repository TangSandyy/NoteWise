<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { useAuthStore } from '~/stores/auth'

definePageMeta({ layout: 'sign-in-request', guestOnly: true })
useHead({ title: 'Not logged in' })

const route = useRoute()
const auth = useAuthStore()
const { pending, error } = storeToRefs(auth)
</script>

<template>
  <div>
    <h1 class="mb-6 text-2xl font-semibold">
      Not logged in
    </h1>

    <p
      v-if="error"
      class="mb-4 text-sm text-error"
      role="alert"
    >
      {{ error }}
    </p>
    <p
      v-else
      class="mb-4 text-sm text-muted"
    >
      Sign in to open the page you requested.
    </p>

    <UButton
      type="button"
      :loading="pending === 'login'"
      :disabled="pending === 'register'"
      block
      @click="auth.login(route.query.next)"
    >
      Sign in
    </UButton>

    <p class="mt-6 text-center text-sm text-muted">
      Need an account?
      <UButton
        type="button"
        variant="link"
        class="p-0 underline"
        :loading="pending === 'register'"
        :disabled="pending === 'login'"
        @click="auth.register(route.query.next)"
      >
        Register
      </UButton>
    </p>
  </div>
</template>
