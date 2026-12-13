<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { useCoursesStore } from '~/stores/courses'

const coursesStore = useCoursesStore()
const { courses, status, error } = storeToRefs(coursesStore)

onMounted(() => {
  void coursesStore.loadCourses()
})
</script>

<template>
  <p
    v-if="status === 'loading' || status === 'idle'"
    class="text-sm text-muted"
    role="status"
  >
    Kurse werden geladen …
  </p>

  <div
    v-else-if="status === 'error'"
    class="flex flex-wrap items-center gap-3"
  >
    <p
      class="text-sm text-error"
      role="alert"
    >
      {{ error }}
    </p>
    <UButton
      size="sm"
      variant="outline"
      @click="coursesStore.loadCourses()"
    >
      Erneut versuchen
    </UButton>
  </div>

  <p
    v-else-if="!courses.length"
    class="text-sm text-muted"
    role="status"
  >
    Du hast noch keine Kurse.
  </p>

  <div
    v-else
    class="grid gap-4 sm:grid-cols-3 sm:gap-6"
  >
    <NuxtLink
      v-for="course in courses"
      :key="course.id"
      :to="`/courses/${encodeURIComponent(course.id)}/flashcards`"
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
