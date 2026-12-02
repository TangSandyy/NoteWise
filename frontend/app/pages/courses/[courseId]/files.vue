<script setup lang="ts">
import { formatEntryDate } from '~/data/notewise'
import { useCourseWorkspaceStore } from '~/stores/courseWorkspace'

const courseId = String(useRoute().params.courseId)
const { files, uploadedFiles } = toRefs(useCourseWorkspaceStore().workspaceFor(courseId))
const selected = ref<string[]>([])
const upload = useTemplateRef<HTMLInputElement>('upload')
const info = ref('')
const previewTypes: Record<string, string> = {
  'application/pdf': 'application/pdf',
  'image/png': 'image/png',
  'image/jpeg': 'image/jpeg',
  'image/webp': 'image/webp',
  'image/gif': 'image/gif',
  'text/plain': 'text/plain'
}
const allSelected = computed(() =>
  files.value.length > 0 && files.value.every(file => selected.value.includes(file.id))
)

function toggle(id: string, checked: boolean | 'indeterminate') {
  selected.value = checked === true
    ? [...new Set([...selected.value, id])]
    : selected.value.filter(item => item !== id)
}

function addFiles(event: Event) {
  const input = event.target as HTMLInputElement

  for (const file of Array.from(input.files ?? [])) {
    const id = crypto.randomUUID()
    uploadedFiles.value[id] = URL.createObjectURL(
      new Blob([file], { type: previewTypes[file.type] ?? 'application/octet-stream' })
    )
    files.value.unshift({
      id,
      name: file.name,
      date: new Date().toISOString(),
      type: file.name.includes('.') ? file.name.split('.').pop()!.toUpperCase() : 'Datei'
    })
  }

  if (input.files?.length) info.value = 'Dateien für diese Vorschau hinzugefügt.'
  input.value = ''
}

function remove(id: string) {
  files.value = files.value.filter(item => item.id !== id)
  toggle(id, false)

  const url = uploadedFiles.value[id]
  if (url) URL.revokeObjectURL(url)

  uploadedFiles.value[id] = undefined
  info.value = 'Datei entfernt.'
}

function fileActions(file: (typeof files.value)[number]) {
  const url = uploadedFiles.value[file.id]
  const canOpen = Boolean(url) && ['PDF', 'PNG', 'JPG', 'JPEG', 'WEBP', 'GIF', 'TXT'].includes(file.type)

  return [
    {
      label: 'Öffnen',
      icon: 'i-lucide-file-text',
      to: url,
      target: '_blank',
      rel: 'noopener noreferrer',
      disabled: !canOpen
    },
    {
      label: 'Download',
      icon: 'i-lucide-download',
      to: url,
      download: file.name,
      disabled: !url
    },
    {
      label: 'Löschen',
      icon: 'i-lucide-trash-2',
      color: 'error' as const,
      onSelect: () => remove(file.id)
    }
  ]
}
</script>

<template>
  <div class="p-[clamp(1rem,3vw,3rem)]">
    <div class="overflow-clip rounded-lg border border-workspace-border">
      <div class="flex items-center justify-end gap-2 border-b border-workspace-border px-4 py-3.5">
        <input
          ref="upload"
          type="file"
          multiple
          hidden
          @change="addFiles"
        >
        <UButton
          icon="i-lucide-upload"
          @click="upload?.click()"
        >
          Dokument hochladen
        </UButton>
      </div>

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
                scope="col"
                class="w-[1%]"
              >
                <UCheckbox
                  :model-value="allSelected"
                  aria-label="Alle Dateien auswählen"
                  @update:model-value="checked => files.forEach(file => toggle(file.id, checked))"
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
              v-for="file in files"
              :key="file.id"
            >
              <td>
                <UCheckbox
                  :model-value="selected.includes(file.id)"
                  :aria-label="`${file.name} auswählen`"
                  @update:model-value="toggle(file.id, $event)"
                />
              </td>
              <td class="whitespace-nowrap">
                {{ formatEntryDate(file.date) }}
              </td>
              <td>
                <UBadge
                  :color="file.type === 'PDF' ? 'error' : 'neutral'"
                  variant="subtle"
                >
                  {{ file.type }}
                </UBadge>
              </td>
              <td class="wrap-anywhere">
                {{ file.name }}
              </td>
              <td class="w-[1%]">
                <UDropdownMenu :items="fileActions(file)">
                  <UButton
                    icon="i-lucide-ellipsis-vertical"
                    color="neutral"
                    variant="ghost"
                    :aria-label="`Aktionen für ${file.name}`"
                  />
                </UDropdownMenu>
              </td>
            </tr>
            <tr v-if="!files.length">
              <td colspan="5">
                Noch keine Dokumente vorhanden.
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <p
      v-if="info"
      role="status"
      class="mt-3 text-sm text-muted"
    >
      {{ info }}
    </p>
  </div>
</template>
