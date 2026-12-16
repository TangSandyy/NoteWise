<script setup lang="ts">
import { useCourseWorkspaceStore } from '~/stores/courseWorkspace'

const courseId = String(useRoute().params.courseId)
const { cards } = toRefs(useCourseWorkspaceStore().workspaceFor(courseId))
const query = ref('')
const sort = ref('Reihenfolge')
const sortOptions = ['Reihenfolge', 'Neueste zuerst', 'Älteste zuerst']
const selected = ref<string[]>([])
// Filter cards by name and apply the selected date order.
const visible = computed(() => {
  const term = query.value.trim().toLocaleLowerCase('de')
  const matches = cards.value.filter(card => card.name.toLocaleLowerCase('de').includes(term))

  if (sort.value === 'Neueste zuerst') return matches.sort((a, b) => b.date.localeCompare(a.date))
  if (sort.value === 'Älteste zuerst') return matches.sort((a, b) => a.date.localeCompare(b.date))

  return matches
})
const allSelected = computed(() =>
  visible.value.length > 0 && visible.value.every(card => selected.value.includes(card.id))
)

const activeCard = ref<(typeof cards.value)[number]>()
const viewing = ref(false)
const showAnswer = ref(false)
const creating = ref(false)
const question = ref('')
const answer = ref('')

function toggle(id: string, checked: boolean | 'indeterminate') {
  selected.value = checked === true
    ? [...new Set([...selected.value, id])]
    : selected.value.filter(item => item !== id)
}

// Open the selected card with its answer hidden.
function openCard(card: (typeof cards.value)[number]) {
  activeCard.value = card
  showAnswer.value = false
  viewing.value = true
}

// Create a card from the question and answer, then reset the form.
function addCard() {
  if (!question.value.trim() || !answer.value.trim()) return

  cards.value.push({
    id: crypto.randomUUID(),
    date: new Date().toISOString(),
    name: question.value.trim(),
    question: question.value.trim(),
    answer: answer.value.trim()
  })

  question.value = ''
  answer.value = ''
  creating.value = false
}
</script>

<template>
  <div class="p-[clamp(1rem,3vw,3rem)]">
    <div class="mb-6 flex justify-end">
      <UButton
        icon="i-lucide-plus"
        @click="creating = true"
      >
        Karteikarten generieren
      </UButton>
    </div>

    <div class="min-h-[min(38rem,65vh)] overflow-clip rounded-lg border border-workspace-border">
      <div class="flex items-center justify-between gap-2 border-b border-workspace-border px-4 py-3.5">
        <UInput
          v-model="query"
          icon="i-lucide-search"
          placeholder="Suchen"
          aria-label="Karteikarten suchen"
          class="max-w-40 sm:max-w-56"
        />
        <USelect
          v-model="sort"
          :items="sortOptions"
          aria-label="Karteikarten sortieren"
        />
      </div>

      <div class="mx-auto max-w-[44rem] overflow-x-auto">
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
                  aria-label="Sichtbare Karten auswählen"
                  @update:model-value="checked => visible.forEach(card => toggle(card.id, checked))"
                />
              </th>
              <th scope="col">
                Datum
              </th>
              <th scope="col">
                Name
              </th>
              <th scope="col">
                <span class="sr-only">Aktionen</span>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="card in visible"
              :key="card.id"
            >
              <td>
                <UCheckbox
                  :model-value="selected.includes(card.id)"
                  :aria-label="`${card.name} auswählen`"
                  @update:model-value="toggle(card.id, $event)"
                />
              </td>
              <td class="whitespace-nowrap">
                {{ formatEntryDate(card.date) }}
              </td>
              <td>
                <button
                  type="button"
                  class="text-left hover:underline"
                  @click="openCard(card)"
                >
                  {{ card.name }}
                </button>
              </td>
              <td class="w-[1%]">
                <UDropdownMenu
                  :items="[
                    { label: 'Öffnen', icon: 'i-lucide-eye', onSelect: () => openCard(card) },
                    {
                      label: 'Löschen',
                      icon: 'i-lucide-trash-2',
                      color: 'error',
                      onSelect: () => {
                        cards = cards.filter(item => item.id !== card.id)
                        toggle(card.id, false)
                      }
                    }
                  ]"
                >
                  <UButton
                    icon="i-lucide-ellipsis-vertical"
                    color="neutral"
                    variant="ghost"
                    :aria-label="`Aktionen für ${card.name}`"
                  />
                </UDropdownMenu>
              </td>
            </tr>
            <tr v-if="!visible.length">
              <td colspan="4">
                Keine Karteikarten gefunden.
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <UModal
      v-model:open="creating"
      title="Karteikarte erstellen"
      description="In der Demo kannst du Frage und Antwort selbst eingeben."
    >
      <template #body>
        <form
          class="grid gap-4"
          @submit.prevent="addCard"
        >
          <UFormField
            label="Frage"
            required
          >
            <UInput
              v-model="question"
              class="w-full"
              required
            />
          </UFormField>
          <UFormField
            label="Antwort"
            required
          >
            <UTextarea
              v-model="answer"
              class="w-full"
              required
            />
          </UFormField>
          <UButton
            type="submit"
            class="justify-self-end"
            :disabled="!question.trim() || !answer.trim()"
          >
            Speichern
          </UButton>
        </form>
      </template>
    </UModal>

    <UModal
      v-model:open="viewing"
      :title="activeCard?.name ?? 'Karteikarte'"
      description="Blende die Antwort ein, wenn du bereit bist."
    >
      <template #body>
        <p class="mb-4 font-medium">
          {{ activeCard?.question }}
        </p>
        <p
          v-if="showAnswer"
          class="mb-4 text-muted"
        >
          {{ activeCard?.answer }}
        </p>
        <UButton
          variant="soft"
          @click="showAnswer = !showAnswer"
        >
          {{ showAnswer ? 'Antwort ausblenden' : 'Antwort anzeigen' }}
        </UButton>
      </template>
    </UModal>
  </div>
</template>
