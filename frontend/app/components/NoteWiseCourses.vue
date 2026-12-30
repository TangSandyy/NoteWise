<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { useCoursesStore, type Course } from '~/stores/courses'

const coursesStore = useCoursesStore()
const { courses, status, error } = storeToRefs(coursesStore)
const createOpen = ref(false)
const deleteOpen = ref(false)
const courseToDelete = ref<Course | null>(null)

function confirmDelete(course: Course) {
  courseToDelete.value = course
  deleteOpen.value = true
}

onMounted(() => {
  void coursesStore.loadCourses()
})
</script>

<template>
  <div class="mb-5 flex flex-wrap items-center justify-between gap-3">
    <h1 class="text-[clamp(1.25rem,2vw,1.55rem)] font-bold">
      Meine Kurse
    </h1>
    <UButton
      icon="i-lucide-plus"
      @click="createOpen = true"
    >
      Kurs erstellen
    </UButton>
  </div>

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

  <div
    v-else-if="!courses.length"
    class="flex flex-col items-center gap-3 rounded-xl border border-dashed border-workspace-border px-4 py-10 text-center"
  >
    <UIcon
      name="i-lucide-book-plus"
      class="size-8 text-primary"
    />
    <p
      class="text-sm text-muted"
      role="status"
    >
      Du hast noch keine Kurse. Klicke auf „Kurs erstellen“, um deinen ersten Kurs anzulegen.
    </p>
    <UButton
      icon="i-lucide-plus"
      variant="soft"
      @click="createOpen = true"
    >
      Kurs erstellen
    </UButton>
  </div>

  <div
    v-else
    class="grid gap-4 sm:grid-cols-3 sm:gap-6"
  >
    <div
      v-for="course in courses"
      :key="course.id"
      class="relative"
    >
      <NuxtLink
        :to="`/courses/${encodeURIComponent(course.id)}/flashcards`"
        class="group block h-full rounded-xl"
      >
        <UCard class="h-full min-h-36 border border-workspace-border bg-workspace-surface shadow-none group-hover:border-primary group-focus-visible:border-primary">
          <UIcon
            :name="course.icon"
            class="size-5 text-primary"
          />
          <h2 class="mt-2 pr-6 text-base font-semibold wrap-anywhere">
            {{ course.name }}
          </h2>
          <p class="mt-1 text-sm text-muted">
            Zum Kurs
          </p>
        </UCard>
      </NuxtLink>
      <UButton
        icon="i-lucide-x"
        color="error"
        variant="ghost"
        size="sm"
        class="absolute top-2 right-2"
        :aria-label="`Kurs „${course.name}“ löschen`"
        title="Kurs löschen"
        @click="confirmDelete(course)"
      />
    </div>
  </div>

  <CreateCourseModal v-model:open="createOpen" />
  <DeleteCourseModal
    v-model:open="deleteOpen"
    :course="courseToDelete"
  />
</template>
