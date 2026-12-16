import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { NuxtApp } from '#app'
import { useCourseFlashcards, type Flashcard } from '~/composables/useCourseFlashcards'
import { useFlashcardsStore } from '~/stores/flashcards'
import type { CourseDocument } from '~/utils/courseDocuments'

const fetchApi = vi.fn<NuxtApp['$auth']['fetch']>()
const documentsPath = '/api/courses/42/documents'
const firstDocument = { id: 8, fileName: 'Lecture.pdf', uploadedAt: '2026-12-14T10:00:00' } satisfies CourseDocument
const secondDocument = { ...firstDocument, id: 9, fileName: 'Exercises.pdf' }
const card: Flashcard = { id: 1, question: 'What is a touchpoint?', answer: 'A point of contact.', createdAt: '2026-12-14T10:01:00' }

beforeEach(() => {
  setActivePinia(createPinia())
  vi.stubGlobal('useNuxtApp', () => ({ $auth: { fetch: fetchApi } }))
})

describe('flashcards store', () => {
  it('shares an overview request and reuses generated cards in the same course’s study view', async () => {
    fetchApi
      .mockResolvedValueOnce([firstDocument])
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([card])
    const store = useFlashcardsStore()

    await Promise.all([store.loadCourseDecks('42'), store.loadCourseDecks('42')])
    await store.generateDeck('42', firstDocument.id)
    await expect(store.loadStudyDeck('42', '8')).resolves.toEqual({ document: firstDocument, cards: [card] })
    expect(store.decksFor('42')).toEqual([{ document: firstDocument, cards: [card] }])
    expect(fetchApi).toHaveBeenCalledTimes(3)

    fetchApi.mockResolvedValueOnce(firstDocument).mockResolvedValueOnce([])
    await expect(store.loadStudyDeck('43', '8')).resolves.toEqual({ document: firstDocument, cards: [] })
    expect(fetchApi.mock.calls.slice(3)).toEqual([
      ['/api/courses/43/documents/8'],
      ['/api/courses/43/documents/8/flashcards']
    ])
  })

  it('revalidates a study deck after a document change invalidates its course', async () => {
    fetchApi.mockResolvedValueOnce([firstDocument]).mockResolvedValueOnce([card])
    const store = useFlashcardsStore()
    await store.loadCourseDecks('42')

    store.invalidateCourse('42')
    fetchApi.mockResolvedValueOnce(firstDocument).mockResolvedValueOnce([])
    await expect(store.loadStudyDeck('42', '8')).resolves.toEqual({ document: firstDocument, cards: [] })
    expect(store.decksFor('42')).toEqual([])
  })

  it('keeps new cards when an older overview response arrives after generation', async () => {
    const requestStarted = Promise.withResolvers<undefined>()
    const response = Promise.withResolvers<Flashcard[]>()
    fetchApi
      .mockResolvedValueOnce([firstDocument])
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([firstDocument])
      .mockImplementationOnce(() => {
        requestStarted.resolve(undefined)
        return response.promise
      })
      .mockResolvedValueOnce([card])
    const store = useFlashcardsStore()
    await store.loadCourseDecks('42')

    const refresh = store.loadCourseDecks('42')
    await requestStarted.promise
    await store.generateDeck('42', firstDocument.id)
    response.resolve([])
    await refresh

    expect(store.decksFor('42')).toEqual([{ document: firstDocument, cards: [card] }])
  })
})

describe('course flashcards API', () => {
  it('loads all document decks for a course and keeps each card associated with its document', async () => {
    fetchApi
      .mockResolvedValueOnce([firstDocument, secondDocument])
      .mockResolvedValueOnce([card])
      .mockResolvedValueOnce([])

    await expect(useCourseFlashcards(42).listCourseFlashcardDecks()).resolves.toEqual([
      { document: firstDocument, cards: [card] },
      { document: secondDocument, cards: [] }
    ])
    expect(fetchApi.mock.calls).toEqual([
      [documentsPath],
      [`${documentsPath}/8/flashcards`],
      [`${documentsPath}/9/flashcards`]
    ])
  })

  it('keeps loaded decks and distinguishes a failed request from an empty deck', async () => {
    const thirdDocument = { ...firstDocument, id: 10, fileName: 'Notes.pdf' }
    fetchApi
      .mockResolvedValueOnce([firstDocument, secondDocument, thirdDocument])
      .mockRejectedValueOnce(new Error('Deck unavailable'))
      .mockResolvedValueOnce([card])
      .mockResolvedValueOnce([])

    await expect(useCourseFlashcards(42).listCourseFlashcardDecks()).resolves.toEqual([
      { document: firstDocument, cards: null },
      { document: secondDocument, cards: [card] },
      { document: thirdDocument, cards: [] }
    ])
  })

  it('rejects if the course document list cannot be loaded', async () => {
    const failure = new Error('Document unavailable')
    fetchApi.mockRejectedValueOnce(failure)

    await expect(useCourseFlashcards(42).listCourseFlashcardDecks()).rejects.toBe(failure)
    expect(fetchApi).toHaveBeenCalledExactlyOnceWith(documentsPath)
  })

  it('loads the selected document and its cards directly for the study page', async () => {
    fetchApi.mockResolvedValueOnce(secondDocument).mockResolvedValueOnce([card])

    await expect(useCourseFlashcards(42).getDocumentFlashcardDeck('9')).resolves.toEqual({
      document: secondDocument,
      cards: [card]
    })
    expect(fetchApi.mock.calls).toEqual([
      [`${documentsPath}/9`],
      [`${documentsPath}/9/flashcards`]
    ])
  })

  it('generates cards from the selected document with a bodyless POST', async () => {
    fetchApi.mockResolvedValueOnce([card])

    await expect(useCourseFlashcards(42).generateFlashcards(8)).resolves.toEqual([card])
    expect(fetchApi).toHaveBeenCalledExactlyOnceWith(`${documentsPath}/8/flashcards`, {
      method: 'POST',
      timeout: 120_000
    })
  })
})
