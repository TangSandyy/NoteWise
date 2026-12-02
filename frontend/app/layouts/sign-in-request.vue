<script setup lang="ts">
const route = useRoute()
</script>

<template>
  <UMain class="grid min-h-dvh place-items-center px-4 py-8 [--ui-text-muted:var(--color-zinc-600)] dark:[--ui-text-muted:var(--color-zinc-400)]">
    <div class="w-full max-w-md">
      <div class="mb-5 flex items-center justify-between">
        <NuxtLink
          :to="{ path: '/', query: route.query }"
          class="text-xl font-semibold"
        >
          NoteWise
        </NuxtLink>
        <UColorModeButton />
      </div>
      <UCard>
        <slot />
      </UCard>
    </div>
  </UMain>
</template>
