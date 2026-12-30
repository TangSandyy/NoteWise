<script setup lang="ts">
import type { FlashcardDeck } from '~/composables/useCourseFlashcards'
import { useFlashcardsStore } from '~/stores/flashcards'

definePageMeta({ courseTitle: 'Karteikarten lernen' })

const route = useRoute()
const courseId = computed(() => String(route.params.courseId))
const documentId = computed(() => String(route.params.documentId))
const overviewPath = computed(() => `/courses/${encodeURIComponent(courseId.value)}/flashcards`)
const flashcards = useFlashcardsStore()

const deck = ref<FlashcardDeck>()
const loading = ref(true)
const loadError = ref(false)
const cardIndex = ref(0)
const answerVisible = ref(false)

const currentCard = computed(() => deck.value?.cards[cardIndex.value])

// Load the deck for the current route; ignore results of a deck the user already left.
async function loadDeck() {
  const key = `${courseId.value}/${documentId.value}`
  const isCurrent = () => key === `${courseId.value}/${documentId.value}`
  deck.value = undefined
  loading.value = true
  loadError.value = false
  try {
    const result = await flashcards.loadStudyDeck(courseId.value, documentId.value)
    if (!isCurrent()) return
    deck.value = result
    cardIndex.value = 0
    answerVisible.value = false
  } catch {
    if (!isCurrent()) return
    loadError.value = true
  }
  loading.value = false
}

function moveCard(direction: -1 | 1) {
  const index = cardIndex.value + direction
  if (!deck.value?.cards[index]) return

  cardIndex.value = index
  answerVisible.value = false
}

watch([courseId, documentId], () => void loadDeck(), { immediate: true })
</script>

<template>
  <UContainer
    as="section"
    data-study-layout
    class="min-w-0 max-w-none"
    @keydown.left.exact.prevent="moveCard(-1)"
    @keydown.right.exact.prevent="moveCard(1)"
  >
    <ULink
      :to="overviewPath"
      raw
      class="mb-2 inline-flex items-center gap-1.5 text-sm font-medium text-muted hover:text-highlighted"
    >
      <UIcon
        name="i-lucide-arrow-left"
        class="size-4 shrink-0"
      />
      Zur Karteikartenübersicht
    </ULink>

    <UAlert
      v-if="loading"
      role="status"
      title="Karteikarten werden geladen …"
      color="neutral"
      variant="soft"
    />
    <UAlert
      v-else-if="loadError"
      role="alert"
      title="Das Kartenset konnte nicht geladen werden."
      color="error"
      variant="subtle"
      :actions="[{ label: 'Erneut versuchen', color: 'neutral', variant: 'outline', onClick: loadDeck }]"
    />

    <template v-else-if="deck">
      <UPageHeader
        :as="{ root: 'header', title: 'h2' }"
        :title="formatDocumentName(deck.document.fileName)"
        class="mb-5 border-0 p-0 sm:mb-6"
        :ui="{ title: 'text-xl font-semibold wrap-anywhere sm:text-2xl' }"
      />

      <UEmpty
        v-if="!currentCard"
        icon="i-lucide-copy"
        title="Keine Karteikarten für dieses Dokument"
        class="border-workspace-border"
      />

      <template v-else>
        <UContainer
          data-study-card
          class="relative grid max-w-none px-0 sm:px-0 lg:px-0"
        >
          <Transition
            :key="currentCard.id"
            mode="out-in"
            enter-active-class="motion-safe:[transition:transform_180ms_ease-out]"
            enter-from-class="[transform:rotateY(-90deg)]"
            leave-active-class="motion-safe:[transition:transform_180ms_ease-in]"
            leave-to-class="[transform:rotateY(90deg)]"
          >
            <UCard
              :key="answerVisible ? 'answer' : 'question'"
              data-study-face
              aria-hidden="true"
              class="grid min-w-0 divide-y-0 text-center ring-0"
              :ui="{
                header: 'self-start pt-5 pb-0 text-sm font-medium text-muted sm:pt-6',
                body: 'mx-auto w-full self-center py-5 font-serif font-semibold wrap-anywhere whitespace-pre-wrap sm:py-6',
                footer: 'flex items-center justify-center gap-2 self-end pt-0 pb-5 text-sm text-muted sm:pb-6'
              }"
            >
              <template #header>
                {{ answerVisible ? 'Antwort' : 'Frage' }}
              </template>
              {{ answerVisible ? currentCard.answer : currentCard.question }}
              <template #footer>
                <UIcon name="i-lucide-rotate-cw" />
                Karte umdrehen
              </template>
            </UCard>
          </Transition>
          <UButton
            type="button"
            color="neutral"
            variant="ghost"
            data-study-flip
            class="absolute inset-0 w-full cursor-pointer hover:bg-transparent active:bg-transparent focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-primary"
            :aria-label="answerVisible ? `Antwort. ${currentCard.answer} Karte umdrehen.` : `Frage. ${currentCard.question} Karte umdrehen.`"
            @click="answerVisible = !answerVisible"
          />
        </UContainer>

        <UContainer
          as="nav"
          aria-label="Karten wechseln"
          data-study-navigation
          class="mt-4 grid w-fit max-w-full items-center gap-2 px-0 sm:mt-5 sm:gap-4 sm:px-0 lg:px-0"
        >
          <UButton
            icon="i-lucide-arrow-left"
            color="neutral"
            variant="outline"
            size="sm"
            class="justify-self-end"
            :disabled="cardIndex === 0"
            @click="moveCard(-1)"
          >
            Back
          </UButton>
          <UContainer
            as="p"
            class="px-0 text-center text-sm font-medium whitespace-nowrap text-muted sm:px-0 lg:px-0"
            role="status"
          >
            Karte {{ cardIndex + 1 }} von {{ deck.cards.length }}
          </UContainer>
          <UButton
            trailing-icon="i-lucide-arrow-right"
            color="neutral"
            variant="outline"
            size="sm"
            class="justify-self-start"
            :disabled="cardIndex === deck.cards.length - 1"
            @click="moveCard(1)"
          >
            Next
          </UButton>
        </UContainer>
      </template>
    </template>
  </UContainer>
</template>

<style scoped>
[data-study-layout] {
  max-inline-size: 72rem;
  padding-inline: clamp(1.25rem, 3.5vw, 3.5rem);
  padding-block: clamp(1.5rem, 3vw, 2.5rem) 2.5rem;
}

[data-study-card] {
  min-block-size: clamp(20rem, 47dvh, 24rem);
  perspective: 1200px;
}

[data-study-face] {
  grid-template-rows: 1fr auto 1fr;
  border: 1px solid var(--workspace-border);
  background-color: var(--workspace-surface);
  box-shadow: 0 2px 8px rgb(0 0 0 / 0.06);
}

[data-study-face],
[data-study-flip] {
  border-radius: 1rem;
}

[data-study-face] :deep([data-slot='body']) {
  max-inline-size: 46ch;
  padding-inline: clamp(1.25rem, 4vw, 3rem);
  font-size: clamp(1.25rem, 2.4vw, 1.875rem);
  line-height: 1.4;
}

[data-study-navigation] {
  grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
}

@media (min-width: 40rem) {
  [data-study-card] {
    min-block-size: clamp(24rem, 56dvh, 34rem);
  }
}
</style>
