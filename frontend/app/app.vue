<script setup lang="ts">
useHead({
  titleTemplate: title => title ? `${title} | NoteWise` : 'NoteWise',
  htmlAttrs: { lang: 'en' }
})
</script>

<template>
  <UApp>
    <NuxtLayout>
      <NuxtPage />
    </NuxtLayout>
  </UApp>
</template>
