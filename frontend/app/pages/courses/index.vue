<script setup lang="ts">
useHead({ title: 'Meine Kurse' })
</script>

<template>
  <div class="mx-auto max-w-[66rem] px-4 py-[clamp(1rem,4vw,4rem)]">
    <UCard class="border border-workspace-border bg-workspace shadow-none">
      <h1 class="mb-5 text-[clamp(1.25rem,2vw,1.55rem)] font-bold">
        Meine Kurse
      </h1>
      <NoteWiseCourses />
    </UCard>
  </div>
</template>
