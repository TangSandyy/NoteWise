<script setup lang="ts">
import { useCoursesStore, type Course } from '~/stores/courses'

const open = defineModel<boolean>('open', { default: false })

const props = defineProps<{
  course: Course | null
}>()

const coursesStore = useCoursesStore()
const toast = useToast()

const deleting = ref(false)
const error = ref('')

watch(open, (isOpen) => {
  if (isOpen) error.value = ''
})

// Delete the selected course and close the modal on success.
async function deleteCourse() {
  if (!props.course || deleting.value) return

  const { id, name } = props.course
  deleting.value = true
  error.value = ''
  try {
    await coursesStore.deleteCourse(id)
    open.value = false
    toast.add({
      title: 'Kurs gelöscht',
      description: `„${name}“ wurde gelöscht.`,
      color: 'success'
    })
  } catch {
    error.value = 'Kurs konnte nicht gelöscht werden. Bitte versuche es erneut.'
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <UModal
    v-model:open="open"
    title="Kurs löschen"
    :close="!deleting"
    :dismissible="!deleting"
  >
    <template #body>
      <div class="grid gap-4">
        <p class="text-sm">
          Möchtest du den Kurs <strong class="wrap-anywhere">„{{ course?.name }}“</strong> wirklich löschen?
          Alle Dokumente und Karteikarten in diesem Kurs werden ebenfalls gelöscht.
          Das kann nicht rückgängig gemacht werden.
        </p>

        <p
          v-if="error"
          class="text-sm text-error"
          role="alert"
        >
          {{ error }}
        </p>

        <div class="flex justify-end gap-2">
          <UButton
            color="neutral"
            variant="ghost"
            :disabled="deleting"
            @click="open = false"
          >
            Abbrechen
          </UButton>
          <UButton
            color="error"
            icon="i-lucide-trash-2"
            :loading="deleting"
            @click="deleteCourse"
          >
            Löschen
          </UButton>
        </div>
      </div>
    </template>
  </UModal>
</template>
