<script setup lang="ts">
import type { ButtonProps } from '@nuxt/ui'
import { storeToRefs } from 'pinia'
import { useAuthStore } from '~/stores/auth'

definePageMeta({ layout: false, guestOnly: true })
useHead({ title: 'Welcome' })

const route = useRoute()
const auth = useAuthStore()
const { pending, error } = storeToRefs(auth)
const links = computed<ButtonProps[]>(() => [
  {
    label: 'Sign in',
    trailingIcon: 'i-lucide-arrow-right',
    loading: pending.value === 'login',
    disabled: pending.value === 'register',
    onClick: () => auth.login(route.query.next)
  },
  {
    label: 'Register',
    color: 'neutral',
    variant: 'outline',
    loading: pending.value === 'register',
    disabled: pending.value === 'login',
    onClick: () => auth.register(route.query.next)
  }
])
</script>

<template>
  <div class="nw-guest nw-welcome flex min-h-dvh flex-col">
    <header class="border-b border-default">
      <UContainer class="flex items-center justify-between py-4">
        <NuxtLink
          to="/"
          class="flex items-center gap-2.5 text-xl font-semibold text-highlighted"
        >
          <span class="flex size-9 items-center justify-center rounded-lg bg-primary text-inverted">
            <UIcon
              name="i-lucide-book-open"
              class="size-5"
              aria-hidden="true"
            />
          </span>
          NoteWise
        </NuxtLink>
        <UColorModeButton />
      </UContainer>
    </header>

    <UMain class="flex min-h-0 flex-1 items-center">
      <UPageHero
        orientation="horizontal"
        description="Keep your course files in one place, review them with flashcards, and ask questions as you study."
        :links="links"
        :ui="{
          root: 'w-full',
          container: 'gap-8 py-8 sm:gap-y-12 sm:py-16 lg:gap-16 lg:py-20',
          title: 'text-4xl leading-tight font-medium sm:text-6xl lg:text-7xl',
          description: 'mt-4 max-w-md text-base sm:mt-6 sm:text-xl/8',
          footer: 'mt-6 sm:mt-8',
          links: 'gap-3'
        }"
      >
        <template #title>
          Make your notes <span class="block text-primary">work for you.</span>
        </template>

        <template
          v-if="error"
          #body
        >
          <UAlert
            color="error"
            variant="soft"
            icon="i-lucide-circle-alert"
            :description="error"
            role="alert"
          />
        </template>

        <div class="nw-welcome-preview rounded-3xl border border-default p-6 sm:p-10">
          <div class="nw-welcome-stack">
            <UCard :ui="{ root: 'rounded-xl shadow-lg', header: 'px-4 py-3 sm:px-6' }">
              <template #header>
                <div class="flex items-center gap-2 text-sm font-medium text-primary">
                  <UIcon
                    name="i-lucide-copy"
                    class="size-4 shrink-0"
                    aria-hidden="true"
                  />
                  Flashcard preview
                </div>
              </template>

              <p class="mb-2 text-sm text-muted">
                Service Engineering
              </p>
              <h2 class="text-xl font-medium text-highlighted sm:text-2xl">
                What is a touchpoint?
              </h2>
              <p class="mt-3 text-sm text-muted sm:text-base">
                A moment when a customer interacts with a service provider.
              </p>
            </UCard>
          </div>
        </div>
      </UPageHero>
    </UMain>
  </div>
</template>

<style scoped>
.nw-welcome {
  background:
    radial-gradient(ellipse at 86% 22%, color-mix(in srgb, var(--ui-primary) 8%, transparent), transparent 58%),
    var(--ui-bg);
}

.nw-welcome-preview {
  display: grid;
  min-height: clamp(17rem, 34vw, 28rem);
  place-items: center;
  background:
    radial-gradient(circle, color-mix(in srgb, var(--ui-primary) 28%, transparent) 1px, transparent 1px) center / 18px 18px,
    color-mix(in srgb, var(--ui-primary) 10%, var(--ui-bg));
}

.nw-welcome-stack {
  position: relative;
  isolation: isolate;
  width: min(100%, 22rem);
}

.nw-welcome-stack::before,
.nw-welcome-stack::after {
  position: absolute;
  z-index: -1;
  inset: .5rem;
  border: 1px solid var(--ui-border-accented);
  border-radius: .75rem;
  background: var(--ui-bg);
  content: '';
}

.nw-welcome-stack::before {
  transform: translateY(.5rem) rotate(-6deg);
}

.nw-welcome-stack::after {
  transform: translateY(.5rem) rotate(5deg);
}
</style>
