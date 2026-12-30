<script setup lang="ts">
import type { CourseFlashcardDeck, Flashcard, FlashcardDeck } from '~/composables/useCourseFlashcards'
import { useFlashcardsStore } from '~/stores/flashcards'
import { formatDocumentName } from '~/utils/courseDocuments'

const route = useRoute()
const courseId = computed(() => String(route.params.courseId))
const coursePath = computed(() => `/courses/${encodeURIComponent(courseId.value)}`)
const documentsRoute = computed(() => `${coursePath.value}/documents`)
const flashcards = useFlashcardsStore()

const decks = computed(() => flashcards.decksFor(courseId.value))
const retrying = reactive(new Set<CourseFlashcardDeck['document']['id']>())
const loading = ref(true)
const loadError = ref(false)
const creating = ref(false)
const generating = ref(false)
const selectedDocumentId = ref<string>()
const generationError = ref('')
const statusMessage = ref('')
const previewOpen = ref(false)
const selectedCard = ref<Flashcard>()
const answerVisible = ref(false)

const savedDecks = computed(() => decks.value.filter((deck): deck is FlashcardDeck => Boolean(deck.cards?.length)))
const failedDecks = computed(() => decks.value.filter(deck => deck.cards === null))
const documentOptions = computed(() =>
  decks.value
    .filter(deck => deck.cards?.length === 0)
    .map(({ document }) => ({ label: formatDocumentName(document.fileName), value: String(document.id) }))
)

function openCard(card: Flashcard) {
  selectedCard.value = card
  answerVisible.value = false
  previewOpen.value = true
}

// Load the decks of the current course; ignore results of a course the user already left.
async function loadDecks() {
  const id = courseId.value
  loading.value = true
  loadError.value = false
  try {
    await flashcards.loadCourseDecks(id)
    if (id !== courseId.value) return
  } catch {
    if (id !== courseId.value) return
    loadError.value = true
  }
  loading.value = false
}

async function retryDeck(deck: CourseFlashcardDeck) {
  const { id } = deck.document
  if (retrying.has(id)) return

  retrying.add(id)
  await flashcards.refreshDeck(courseId.value, id).catch(() => undefined)
  retrying.delete(id)
}

function openCreate() {
  selectedDocumentId.value = undefined
  generationError.value = ''
  creating.value = true
}

async function createFlashcards() {
  const deck = decks.value.find(({ document }) => String(document.id) === selectedDocumentId.value)
  if (generating.value || deck?.cards?.length !== 0) return
  const id = courseId.value

  generating.value = true
  generationError.value = ''
  statusMessage.value = ''

  try {
    const cards = await flashcards.generateDeck(id, deck.document.id)
    statusMessage.value = cards.length
      ? 'Karteikarten wurden erstellt.'
      : 'Für dieses Dokument wurden keine Karteikarten erstellt.'
    creating.value = false
  } catch (error) {
    const status = error && typeof error === 'object' && 'statusCode' in error ? error.statusCode : undefined
    if (status === 409) {
      // Another request may have already generated and saved this deck.
      const savedCards = await flashcards.refreshDeck(id, deck.document.id).catch(() => undefined)
      if (savedCards?.length) {
        statusMessage.value = 'Die vorhandenen Karteikarten wurden geladen.'
        creating.value = false
      } else {
        generationError.value = 'Für dieses Dokument läuft möglicherweise bereits eine Erstellung. Bitte versuche es später erneut.'
      }
    } else if (status === 422) {
      generationError.value = 'Dieses Dokument enthält keinen lesbaren Text. Bitte wähle ein anderes Dokument.'
    } else {
      generationError.value = 'Karteikarten konnten nicht erstellt werden. Bitte versuche es erneut.'
    }
  } finally {
    generating.value = false
  }
}

// Reload whenever the course changes, even if this page instance is reused.
watch(courseId, () => {
  creating.value = false
  previewOpen.value = false
  statusMessage.value = ''
  generationError.value = ''
  retrying.clear()
  void loadDecks()
}, { immediate: true })
</script>

<template>
  <div class="space-y-4 p-[clamp(1rem,3vw,3rem)]">
    <p
      v-if="loading"
      class="text-sm text-muted"
      role="status"
    >
      Karteikarten werden geladen …
    </p>

    <div
      v-else-if="loadError"
      class="flex flex-wrap items-center gap-3"
    >
      <p
        class="text-sm text-error"
        role="alert"
      >
        Karteikarten konnten nicht geladen werden.
      </p>
      <UButton
        color="neutral"
        variant="outline"
        @click="loadDecks"
      >
        Erneut versuchen
      </UButton>
    </div>

    <UEmpty
      v-else-if="!savedDecks.length && !failedDecks.length"
      icon="i-lucide-copy"
      title="Noch keine Karteikarten"
      description="Erstelle Karteikarten aus einem hochgeladenen PDF."
      class="min-h-72 border-workspace-border"
    >
      <template #actions>
        <UButton
          icon="i-lucide-plus"
          @click="openCreate"
        >
          Karteikarten erstellen
        </UButton>
      </template>
    </UEmpty>

    <template v-else>
      <div class="flex justify-end">
        <UButton
          icon="i-lucide-plus"
          @click="openCreate"
        >
          Karteikarten erstellen
        </UButton>
      </div>

      <ul
        v-if="savedDecks.length"
        class="space-y-4"
      >
        <li
          v-for="deck in savedDecks"
          :key="deck.document.id"
        >
          <UCard
            class="overflow-hidden border border-workspace-border bg-workspace-surface shadow-none"
            :ui="{ header: 'bg-workspace', body: 'p-0 sm:p-0' }"
          >
            <template #header>
              <div class="flex flex-wrap items-center justify-between gap-3">
                <div class="min-w-0">
                  <h2 class="font-semibold wrap-anywhere">
                    {{ formatDocumentName(deck.document.fileName) }}
                  </h2>
                  <p class="text-sm text-muted">
                    {{ deck.cards.length }} {{ deck.cards.length === 1 ? 'Karte' : 'Karten' }}
                  </p>
                </div>
                <UButton
                  :to="`${coursePath}/flashcards/${encodeURIComponent(String(deck.document.id))}/learn`"
                  icon="i-lucide-play"
                  variant="soft"
                >
                  Set lernen
                </UButton>
              </div>
            </template>

            <ul class="divide-y divide-workspace-border">
              <li
                v-for="card in deck.cards"
                :key="card.id"
              >
                <UButton
                  color="neutral"
                  variant="ghost"
                  trailing-icon="i-lucide-chevron-right"
                  class="w-full justify-between rounded-none px-4 py-3 text-left focus-visible:ring-inset sm:px-6"
                  @click="openCard(card)"
                >
                  <span class="min-w-0 wrap-anywhere">{{ card.question }}</span>
                </UButton>
              </li>
            </ul>
          </UCard>
        </li>
      </ul>

      <ul
        v-if="failedDecks.length"
        class="space-y-4"
      >
        <li
          v-for="deck in failedDecks"
          :key="deck.document.id"
        >
          <UCard class="border border-workspace-border bg-workspace-surface shadow-none">
            <div class="flex flex-wrap items-center justify-between gap-3">
              <div class="min-w-0">
                <h2 class="font-semibold wrap-anywhere">
                  {{ formatDocumentName(deck.document.fileName) }}
                </h2>
                <p
                  class="text-sm text-error"
                  role="alert"
                >
                  Karteikarten konnten nicht geladen werden.
                </p>
              </div>
              <UButton
                color="neutral"
                variant="outline"
                :loading="retrying.has(deck.document.id)"
                @click="retryDeck(deck)"
              >
                Erneut versuchen
              </UButton>
            </div>
          </UCard>
        </li>
      </ul>
    </template>

    <p
      v-if="statusMessage"
      class="text-sm text-muted"
      role="status"
    >
      {{ statusMessage }}
    </p>

    <UModal
      v-model:open="creating"
      title="Karteikarten erstellen"
      description="Wähle ein PDF aus deinem Kurs."
      :close="!generating"
      :dismissible="!generating"
    >
      <template #body>
        <div
          v-if="!documentOptions.length"
          class="grid gap-4"
        >
          <p
            v-if="failedDecks.length"
            class="text-sm text-muted"
          >
            Versuche zuerst, die fehlenden Kartensets erneut zu laden.
          </p>
          <p
            v-else
            class="text-sm text-muted"
          >
            {{ decks.length ? 'Für alle Kursdokumente gibt es bereits Karteikarten.' : 'Lade zuerst ein PDF in diesem Kurs hoch.' }}
          </p>
          <UButton
            :to="documentsRoute"
            variant="soft"
            class="justify-self-start"
          >
            Zu den Dokumenten
          </UButton>
        </div>

        <form
          v-else
          class="grid gap-4"
          @submit.prevent="createFlashcards"
        >
          <UFormField
            label="PDF-Dokument"
            required
          >
            <USelect
              v-model="selectedDocumentId"
              :items="documentOptions"
              :disabled="generating"
              placeholder="Dokument auswählen"
              class="w-full"
              @update:model-value="generationError = ''"
            />
          </UFormField>

          <p
            v-if="generationError"
            class="text-sm text-error"
            role="alert"
          >
            {{ generationError }}
          </p>
          <p
            v-if="generating"
            class="text-sm text-muted"
            role="status"
          >
            Karteikarten werden erstellt …
          </p>

          <UButton
            type="submit"
            :disabled="!selectedDocumentId || generating"
            :loading="generating"
            class="justify-self-end"
          >
            Karteikarten generieren
          </UButton>
        </form>
      </template>
    </UModal>

    <UModal
      v-model:open="previewOpen"
      :title="selectedCard?.question"
      :ui="{ title: 'wrap-anywhere whitespace-pre-wrap' }"
    >
      <template #body>
        <div
          v-if="selectedCard"
          class="space-y-4"
        >
          <p
            v-if="answerVisible"
            class="text-sm wrap-anywhere whitespace-pre-wrap"
          >
            {{ selectedCard.answer }}
          </p>
          <UButton
            variant="soft"
            :aria-expanded="answerVisible"
            @click="answerVisible = !answerVisible"
          >
            {{ answerVisible ? 'Antwort ausblenden' : 'Antwort anzeigen' }}
          </UButton>
        </div>
      </template>
    </UModal>
  </div>
</template>
