<script setup lang="ts">
import { de } from '@nuxt/ui/locale'

useHead({ title: 'Dashboard' })

const calendarDay = shallowRef()
</script>

<template>
  <div class="mx-auto grid max-w-[66rem] gap-[clamp(1.25rem,4vw,4rem)] px-4 py-[clamp(1rem,4vw,4rem)]">
    <UCard class="border border-workspace-border bg-workspace shadow-none">
      <h1 class="mb-5 text-[clamp(1.25rem,2vw,1.55rem)] font-bold">
        Meine Kurse
      </h1>
      <NoteWiseCourses />
    </UCard>

    <UCard class="border border-workspace-border bg-workspace shadow-none">
      <h2 class="mb-4 text-[clamp(1.25rem,2vw,1.55rem)] font-bold">
        Mein Kalender
      </h2>
      <UApp :locale="de">
        <UCalendar
          v-model="calendarDay"
          :week-starts-on="1"
          class="w-full"
          :ui="{
            grid: 'w-full',
            headCell: 'text-primary',
            cell: 'w-[14.285%]',
            cellTrigger: 'w-full h-10 rounded-full'
          }"
        />
      </UApp>
    </UCard>
  </div>
</template>
