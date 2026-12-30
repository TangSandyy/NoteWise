<script setup lang="ts">
import DocumentUpload from '~/components/DocumentUpload.vue'
import { useFlashcardsStore } from '~/stores/flashcards'
import { courseDocumentsPath, type CourseDocument } from '~/utils/courseDocuments'

const route = useRoute()
const { $auth } = useNuxtApp()
const flashcards = useFlashcardsStore()
const upload = useTemplateRef<InstanceType<typeof DocumentUpload>>('upload')

const courseId = computed(() => String(route.params.courseId))
const documents = ref<CourseDocument[]>([])
const loadingDocuments = ref(false)
const uploading = ref(false)
const deletingDocumentId = ref<string | number | null>(null)
const error = ref('')
const documentsError = ref('')
const statusMessage = ref('')
const selected = ref<string[]>([])
const allSelected = computed(() =>
  documents.value.length > 0
  && documents.value.every(document => selected.value.includes(String(document.id)))
)

// Track selected documents by string ID so numeric and string IDs work alike.
function toggleDocument(id: string | number, checked: boolean | 'indeterminate') {
  const documentId = String(id)
  selected.value = checked === true
    ? [...new Set([...selected.value, documentId])]
    : selected.value.filter(selectedId => selectedId !== documentId)
}

// Fetch the course's documents and show an error if the request fails.
async function loadDocuments() {
  const id = courseId.value
  loadingDocuments.value = true
  documentsError.value = ''

  try {
    const result = await $auth.fetch<CourseDocument[]>(courseDocumentsPath(id))
    // Ignore responses for a course the user already switched away from.
    if (id !== courseId.value) return
    documents.value = result
  } catch {
    if (id !== courseId.value) return
    documentsError.value = 'Dokumente konnten nicht geladen werden. Bitte versuche es erneut.'
  }
  loadingDocuments.value = false
}

// Delete the document from the course, then remove it from the list and selection.
async function deleteDocument(document: CourseDocument) {
  const id = courseId.value
  deletingDocumentId.value = document.id
  error.value = ''
  statusMessage.value = ''

  try {
    await $auth.fetch(
      `${courseDocumentsPath(id)}/${encodeURIComponent(String(document.id))}`,
      { method: 'DELETE' }
    )
    flashcards.invalidateCourse(id)
    documents.value = documents.value.filter(item => item.id !== document.id)
    toggleDocument(document.id, false)
    statusMessage.value = 'Dokument wurde gelöscht.'
  } catch {
    error.value = 'Dokument konnte nicht gelöscht werden. Bitte versuche es erneut.'
  } finally {
    deletingDocumentId.value = null
  }
}

// Upload the file, clear the picker, and refresh the document list.
async function handleUpload(file: File) {
  const id = courseId.value
  uploading.value = true
  error.value = ''
  statusMessage.value = ''

  try {
    await uploadCourseDocument($auth.fetch, id, file)
    flashcards.invalidateCourse(id)
    upload.value?.reset()
    statusMessage.value = 'Dokument wurde hochgeladen.'
    await loadDocuments()
  } catch {
    error.value = 'Dokument konnte nicht hochgeladen werden. Bitte versuche es erneut.'
  } finally {
    uploading.value = false
  }
}

// Reload whenever the course changes, even if this page instance is reused.
watch(courseId, () => {
  documents.value = []
  selected.value = []
  error.value = ''
  statusMessage.value = ''
  void loadDocuments()
}, { immediate: true })
</script>

<template>
  <div class="p-[clamp(1rem,3vw,3rem)]">
    <div class="space-y-6">
      <DocumentUpload
        ref="upload"
        :loading="uploading"
        @upload="handleUpload"
      />

      <div class="overflow-clip rounded-lg border border-workspace-border">
        <div class="overflow-x-auto">
          <table
            class="w-full border-collapse text-left text-sm
            [&_:is(th,td)]:px-2 [&_:is(th,td)]:py-[.65rem]
            min-[761px]:[&_:is(th,td)]:px-4 min-[761px]:[&_:is(th,td)]:py-[.85rem]
            [&_th]:font-semibold [&_td]:border-t [&_td]:border-workspace-border [&_td]:text-muted"
          >
            <thead>
              <tr>
                <th
                  class="w-[1%]"
                  scope="col"
                >
                  <UCheckbox
                    :model-value="allSelected"
                    aria-label="Alle Dokumente auswählen"
                    :disabled="!documents.length"
                    @update:model-value="checked => documents.forEach(document => toggleDocument(document.id, checked))"
                  />
                </th>
                <th scope="col">
                  Upload
                </th>
                <th scope="col">
                  Typ
                </th>
                <th scope="col">
                  Datei
                </th>
                <th scope="col">
                  <span class="sr-only">Aktionen</span>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="document in documents"
                :key="document.id"
              >
                <td>
                  <UCheckbox
                    :model-value="selected.includes(String(document.id))"
                    :aria-label="`${formatDocumentName(document.fileName)} auswählen`"
                    @update:model-value="toggleDocument(document.id, $event)"
                  />
                </td>
                <td class="whitespace-nowrap">
                  {{ formatEntryDate(document.uploadedAt) }}
                </td>
                <td>
                  <UBadge
                    color="error"
                    variant="subtle"
                  >
                    PDF
                  </UBadge>
                </td>
                <td class="wrap-anywhere">
                  {{ formatDocumentName(document.fileName) }}
                </td>
                <td class="w-[1%]">
                  <UDropdownMenu
                    :items="[{
                      label: 'Löschen',
                      icon: 'i-lucide-trash-2',
                      color: 'error',
                      disabled: deletingDocumentId === document.id,
                      onSelect: () => deleteDocument(document)
                    }]"
                  >
                    <UButton
                      icon="i-lucide-ellipsis-vertical"
                      color="neutral"
                      variant="ghost"
                      :loading="deletingDocumentId === document.id"
                      :aria-label="`Aktionen für ${formatDocumentName(document.fileName)}`"
                    />
                  </UDropdownMenu>
                </td>
              </tr>
              <tr v-if="loadingDocuments">
                <td
                  colspan="5"
                  class="text-sm text-muted"
                  role="status"
                >
                  Dokumente werden geladen …
                </td>
              </tr>
              <tr v-else-if="documentsError">
                <td colspan="5">
                  <div class="flex flex-wrap items-center justify-between gap-3">
                    <span
                      class="text-sm text-error"
                      role="alert"
                    >
                      {{ documentsError }}
                    </span>
                    <UButton
                      size="sm"
                      variant="outline"
                      @click="loadDocuments"
                    >
                      Erneut versuchen
                    </UButton>
                  </div>
                </td>
              </tr>
              <tr v-else-if="!documents.length">
                <td
                  colspan="5"
                  class="text-sm text-muted"
                >
                  Noch keine Dokumente vorhanden.
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <p
        v-if="error"
        role="alert"
        class="text-sm text-error"
      >
        {{ error }}
      </p>

      <p
        v-if="statusMessage"
        role="status"
        class="text-sm text-muted"
      >
        {{ statusMessage }}
      </p>
    </div>
  </div>
</template>
