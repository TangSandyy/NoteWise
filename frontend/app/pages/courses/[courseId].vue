<script setup lang="ts">
import { storeToRefs } from 'pinia'
import type { DropdownMenuItem } from '@nuxt/ui'
import { courseSections } from '~/data/navigation'
import { useCoursesStore } from '~/stores/courses'

const route = useRoute()
const coursesStore = useCoursesStore()
const { courses, status, error } = storeToRefs(coursesStore)
const courseId = computed(() => String(route.params.courseId))
const coursePath = computed(() => `/courses/${encodeURIComponent(courseId.value)}`)
const course = computed(() => courses.value.find(item => item.id === courseId.value))
const section = computed(() => courseSections.find(({ path }) => {
  const sectionPath = `${coursePath.value}/${path}`
  return route.path === sectionPath || route.path.startsWith(`${sectionPath}/`)
}))
const title = computed(() => typeof route.meta.courseTitle === 'string'
  ? route.meta.courseTitle
  : section.value?.title ?? 'Kursübersicht'
)
const sidebarOpen = ref(true)

// Switch to another course while staying in the current section (e.g. Dokumente).
const courseSwitcherItems = computed<DropdownMenuItem[][]>(() => [
  [
    { type: 'label', label: 'Kurs wechseln' },
    ...courses.value.map(item => ({
      label: item.name,
      icon: item.icon,
      to: `/courses/${encodeURIComponent(item.id)}/${section.value?.path ?? 'flashcards'}`,
      active: item.id === courseId.value,
      color: item.id === courseId.value ? 'primary' as const : undefined
    }))
  ],
  [
    { label: 'Alle Kurse', icon: 'i-lucide-layout-grid', to: '/courses' }
  ]
])

// Ensure direct links can resolve the course from the shared list.
onMounted(() => {
  void coursesStore.loadCourses()
})

useHead({ title })
</script>

<template>
  <div
    class="grid min-h-[inherit] grid-cols-1"
    :class="{ 'min-[761px]:grid-cols-[16.5rem_minmax(0,1fr)]': sidebarOpen }"
  >
    <aside
      v-if="sidebarOpen"
      id="course-sidebar"
      class="border-b border-workspace-border bg-workspace p-4 min-[761px]:border-r min-[761px]:border-b-0"
    >
      <UDropdownMenu
        :items="courseSwitcherItems"
        :content="{ align: 'start' }"
        :ui="{ content: 'w-(--reka-dropdown-menu-trigger-width) min-w-56' }"
      >
        <UButton
          color="neutral"
          variant="outline"
          :icon="course?.icon ?? 'i-lucide-book-open'"
          trailing-icon="i-lucide-chevrons-up-down"
          :aria-label="`Kurs wechseln, aktuell: ${course?.name ?? `Kurs ${courseId}`}`"
          block
          :ui="{ trailingIcon: 'ms-auto' }"
        >
          {{ course?.name ?? `Kurs ${courseId}` }}
        </UButton>
      </UDropdownMenu>

      <nav
        aria-label="Kursnavigation"
        class="mt-2 flex flex-wrap gap-1 min-[761px]:mt-6 min-[761px]:grid"
      >
        <UButton
          v-for="item in courseSections"
          :key="item.path"
          :to="`${coursePath}/${item.path}`"
          :aria-current="section?.path === item.path ? (route.path === `${coursePath}/${item.path}` ? 'page' : 'location') : undefined"
          :icon="item.icon"
          :color="section?.path === item.path ? 'primary' : 'neutral'"
          variant="ghost"
          block
          class="w-auto justify-start min-[761px]:w-full"
        >
          {{ item.label }}
        </UButton>
      </nav>
    </aside>

    <section class="flex min-w-0 flex-col bg-workspace-surface">
      <header class="flex min-h-16.5 items-center gap-2 border-b border-workspace-border bg-workspace px-[clamp(.75rem,2vw,2rem)] py-2">
        <UButton
          :icon="sidebarOpen ? 'i-lucide-panel-left-close' : 'i-lucide-panel-left-open'"
          :aria-label="sidebarOpen ? 'Kursnavigation ausblenden' : 'Kursnavigation einblenden'"
          :aria-expanded="sidebarOpen"
          color="neutral"
          variant="ghost"
          @click="sidebarOpen = !sidebarOpen"
        />
        <h1 class="font-semibold">
          {{ title }}
        </h1>
      </header>

      <div
        v-if="status === 'idle' || status === 'loading'"
        class="p-6 text-sm text-muted"
        role="status"
      >
        Kurs wird geladen …
      </div>
      <div
        v-else-if="status === 'error'"
        class="flex flex-wrap items-center gap-3 p-6"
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
        v-else-if="!course"
        class="p-6 text-sm text-muted"
        role="status"
      >
        Kurs nicht gefunden.
      </p>
      <NuxtPage
        v-else
        :page-key="route.path"
      />
    </section>
  </div>
</template>
