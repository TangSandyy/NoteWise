<script setup lang="ts">
import { useLocale } from '@nuxt/ui/composables/useLocale'
import { formatDocumentName } from '~/utils/courseDocuments'

const file = ref<File | null>(null)
const toast = useToast()
const appConfig = useAppConfig()
const { t } = useLocale()

const MAX_FILE_SIZE = 20 * 1024 * 1024

const emit = defineEmits<{
  upload: [file: File]
}>()

const props = defineProps<{
  loading?: boolean
}>()

// Validate the selected PDF before handing it to the parent for upload.
function uploadDocument() {
  if (!file.value || props.loading) return

  if (file.value.type !== 'application/pdf') {
    toast.add({
      title: 'Ungültiges Dateiformat',
      description: 'Bitte wähle eine PDF-Datei aus.',
      color: 'error'
    })
    return
  }

  if (file.value.size > MAX_FILE_SIZE) {
    toast.add({
      title: 'Datei zu groß',
      description: 'Maximal 20 MB sind erlaubt.',
      color: 'error'
    })
    return
  }

  emit('upload', file.value)
}

// Clear the selected file after the parent finishes uploading it.
function reset() {
  file.value = null
}

defineExpose({ reset })
</script>

<template>
  <UCard>
    <template #header>
      <h2 class="text-xl font-semibold">
        Dokument hochladen
      </h2>
    </template>

    <div class="space-y-4">
      <UFileUpload
        v-model="file"
        accept="application/pdf"
        icon="i-lucide-cloud-upload"
        label="Datei auswählen oder hierher ziehen"
        description="PDF, maximal 20 MB"
        layout="list"
        :disabled="loading"
        class="w-full min-h-48"
      >
        <template #file-name="{ file: selectedFile }">
          {{ formatDocumentName(selectedFile.name) }}
        </template>
        <template #file-trailing="{ file: selectedFile, index, removeFile, ui }">
          <UButton
            color="neutral"
            variant="link"
            :class="ui.fileTrailingButton()"
            :disabled="loading"
            :aria-label="t('fileUpload.removeFile', { filename: formatDocumentName(selectedFile.name) })"
            :trailing-icon="appConfig.ui.icons.close"
            @click.stop.prevent="removeFile(index)"
          />
        </template>
      </UFileUpload>

      <UButton
        label="Dokument hochladen"
        icon="i-lucide-upload"
        :color="file && !loading ? 'primary' : 'neutral'"
        :disabled="isDocumentUploadDisabled(file, loading)"
        :loading="loading"
        block
        @click="uploadDocument"
      />
    </div>
  </UCard>
</template>
