import { defineStore } from 'pinia'
import { useCourseFlashcards, type CourseFlashcardDeck, type FlashcardDeck } from '~/composables/useCourseFlashcards'
import type { CourseDocument } from '~/utils/courseDocuments'

interface CourseFlashcards {
  decks: CourseFlashcardDeck[]
}

const overviewRequests = new WeakMap<CourseFlashcards, Promise<void>>()

function courseKey(courseId: string) {
  return `course:${courseId}`
}

function findDeck(course: CourseFlashcards, documentId: CourseDocument['id']) {
  return course.decks.find(({ document }) => String(document.id) === String(documentId))
}

export const useFlashcardsStore = defineStore('flashcards', {
  state: (): { courses: Partial<Record<string, CourseFlashcards>> } => ({
    courses: {}
  }),
  getters: {
    decksFor: state => (courseId: string) => state.courses[courseKey(courseId)]?.decks ?? []
  },
  actions: {
    courseFor(courseId: string) {
      const key = courseKey(courseId)
      this.courses[key] ??= { decks: [] }
      return this.courses[key]
    },

    loadCourseDecks(courseId: string) {
      const course = this.courseFor(courseId)
      const currentRequest = overviewRequests.get(course)
      if (currentRequest) return currentRequest

      const previousCards = new Map(course.decks.map(({ document, cards }) => [String(document.id), cards]))
      const request = useCourseFlashcards(courseId).listCourseFlashcardDecks()
        .then((decks) => {
          // Keep cards updated by generation or retry during the overview fetch.
          const currentCards = new Map(course.decks.map(({ document, cards }) => [String(document.id), cards]))
          course.decks = decks.map((deck) => {
            const id = String(deck.document.id)
            const cards = currentCards.get(id)
            return cards !== undefined && cards !== previousCards.get(id) ? { ...deck, cards } : deck
          })
        })
        .finally(() => overviewRequests.delete(course))
      overviewRequests.set(course, request)
      return request
    },

    async loadStudyDeck(courseId: string, documentId: CourseDocument['id']): Promise<FlashcardDeck> {
      const course = this.courses[courseKey(courseId)]
      const deck = course && findDeck(course, documentId)
      if (deck?.cards?.length) return { document: deck.document, cards: deck.cards }

      return useCourseFlashcards(courseId).getDocumentFlashcardDeck(documentId)
    },

    async refreshDeck(courseId: string, documentId: CourseDocument['id']) {
      const course = this.courseFor(courseId)
      const cards = await useCourseFlashcards(courseId).listDocumentFlashcards(documentId)
      const deck = findDeck(course, documentId)
      if (deck) deck.cards = cards
      return cards
    },

    async generateDeck(courseId: string, documentId: CourseDocument['id']) {
      const course = this.courseFor(courseId)
      const cards = await useCourseFlashcards(courseId).generateFlashcards(documentId)
      const deck = findDeck(course, documentId)
      if (deck) deck.cards = cards
      return cards
    },

    invalidateCourse(courseId: string) {
      this.courses[courseKey(courseId)] = undefined
    }
  }
})
