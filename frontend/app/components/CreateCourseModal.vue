<script setup lang="ts">
import { useCoursesStore, type Course } from '~/stores/courses'

const MAX_FIELD_LENGTH = 20

const open = defineModel<boolean>('open', { default: false })

const emit = defineEmits<{
  created: [course: Course]
}>()

const coursesStore = useCoursesStore()
const toast = useToast()

const form = reactive({ name: '', courseNumber: '', semester: '' })
const saving = ref(false)
const error = ref('')

const canSubmit = computed(() => form.name.trim().length > 0 && !saving.value)

// Start with an empty form every time the modal opens.
watch(open, (isOpen) => {
  if (!isOpen) return
  form.name = ''
  form.courseNumber = ''
  form.semester = ''
  error.value = ''
})

// Send the new course to the backend and close the modal on success.
async function createCourse() {
  if (!canSubmit.value) return

  saving.value = true
  error.value = ''
  try {
    const course = await coursesStore.createCourse({ ...form })
    open.value = false
    toast.add({
      title: 'Kurs erstellt',
      description: `„${course.name}“ wurde angelegt.`,
      color: 'success'
    })
    emit('created', course)
  } catch {
    error.value = 'Kurs konnte nicht erstellt werden. Bitte überprüfe deine Eingaben und versuche es erneut.'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <UModal
    v-model:open="open"
    title="Kurs erstellen"
    description="Lege einen neuen Kurs für deine Unterlagen an."
    :close="!saving"
    :dismissible="!saving"
  >
    <template #body>
      <form
        class="grid gap-4"
        @submit.prevent="createCourse"
      >
        <UFormField
          label="Kursname"
          required
        >
          <UInput
            v-model="form.name"
            placeholder="z. B. Service Engineering"
            :disabled="saving"
            autofocus
            class="w-full"
          />
        </UFormField>

        <UFormField
          label="Kursnummer"
          hint="Optional"
        >
          <UInput
            v-model="form.courseNumber"
            placeholder="z. B. 258.401"
            :maxlength="MAX_FIELD_LENGTH"
            :disabled="saving"
            class="w-full"
          />
        </UFormField>

        <UFormField
          label="Semester"
          hint="Optional"
        >
          <UInput
            v-model="form.semester"
            placeholder="z. B. WS 2026/27"
            :maxlength="MAX_FIELD_LENGTH"
            :disabled="saving"
            class="w-full"
          />
        </UFormField>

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
            :disabled="saving"
            @click="open = false"
          >
            Abbrechen
          </UButton>
          <UButton
            type="submit"
            icon="i-lucide-plus"
            :disabled="!canSubmit"
            :loading="saving"
          >
            Kurs erstellen
          </UButton>
        </div>
      </form>
    </template>
  </UModal>
</template>
