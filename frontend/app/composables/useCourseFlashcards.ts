import { courseDocumentsPath, type CourseDocument } from '~/utils/courseDocuments'

export interface Flashcard {
  id: number
  question: string
  answer: string
  createdAt: string
}

export interface CourseFlashcardDeck {
  document: CourseDocument
  cards: Flashcard[] | null
}

export interface FlashcardDeck extends CourseFlashcardDeck {
  cards: Flashcard[]
}

export function useCourseFlashcards(courseId: string | number) {
  const { $auth } = useNuxtApp()
  const documentsPath = courseDocumentsPath(courseId)

  function documentPath(documentId: CourseDocument['id']) {
    return `${documentsPath}/${encodeURIComponent(String(documentId))}`
  }

  function listDocuments() {
    return $auth.fetch<CourseDocument[]>(documentsPath)
  }

  function listDocumentFlashcards(documentId: CourseDocument['id']) {
    return $auth.fetch<Flashcard[]>(`${documentPath(documentId)}/flashcards`)
  }

  async function getDocumentFlashcardDeck(documentId: CourseDocument['id']): Promise<FlashcardDeck> {
    const [document, cards] = await Promise.all([
      $auth.fetch<CourseDocument>(documentPath(documentId)),
      listDocumentFlashcards(documentId)
    ])
    return { document, cards }
  }

  async function listCourseFlashcardDecks(): Promise<CourseFlashcardDeck[]> {
    const documents = await listDocuments()
    return Promise.all(documents.map(async document => ({
      document,
      cards: await listDocumentFlashcards(document.id).catch(() => null)
    })))
  }

  function generateFlashcards(documentId: CourseDocument['id']) {
    // The backend waits for AI generation before returning the saved cards.
    return $auth.fetch<Flashcard[]>(`${documentPath(documentId)}/flashcards`, {
      method: 'POST',
      timeout: 120_000
    })
  }

  return { listDocuments, listDocumentFlashcards, getDocumentFlashcardDeck, listCourseFlashcardDecks, generateFlashcards }
}
