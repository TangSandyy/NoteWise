<script setup lang="ts">
useHead({ title: 'Meine Kurse' })
</script>

<template>
  <div class="mx-auto max-w-[66rem] px-4 py-[clamp(1rem,4vw,4rem)]">
    <UCard class="border border-workspace-border bg-workspace shadow-none">
      <NoteWiseCourses />
    </UCard>
  </div>
</template>
