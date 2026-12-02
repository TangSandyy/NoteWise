<script setup lang="ts">
const route = useRoute()

await navigateTo(
  `/courses/${encodeURIComponent(String(route.params.courseId))}/flashcards`,
  { replace: true }
)
</script>

<template>
  <div />
</template>
