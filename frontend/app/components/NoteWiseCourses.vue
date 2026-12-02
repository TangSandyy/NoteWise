<script setup lang="ts">
import { courses } from '~/data/notewise'
</script>

<template>
  <div class="grid gap-4 sm:grid-cols-3 sm:gap-6">
    <NuxtLink
      v-for="course in courses"
      :key="course.id"
      :to="`/courses/${course.id}/flashcards`"
      class="group block rounded-xl"
    >
      <UCard class="h-full min-h-36 border border-workspace-border bg-workspace-surface shadow-none group-hover:border-primary group-focus-visible:border-primary">
        <UIcon
          :name="course.icon"
          class="size-5 text-primary"
        />
        <h2 class="mt-2 text-base font-semibold">
          {{ course.name }}
        </h2>
        <p class="mt-1 text-sm text-muted">
          Zum Kurs
        </p>
      </UCard>
    </NuxtLink>
  </div>
</template>
