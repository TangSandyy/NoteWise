import { defineStore } from 'pinia'
import { courses } from '~/data/notewise'

interface Entry {
  id: string
  date: string
  name: string
}

interface Flashcard extends Entry {
  question: string
  answer: string
}

interface CourseFile extends Entry {
  type: string
}

interface Message {
  role: 'assistant' | 'user'
  text: string
}

interface CourseWorkspace {
  cards: Flashcard[]
  files: CourseFile[]
  uploadedFiles: Record<string, string | undefined>
  messages: Message[]
}

const sampleDates = [
  '2026-03-10T19:45:00',
  '2026-03-10T15:55:00',
  '2026-03-11T15:30:00',
  '2026-03-11T10:10:00',
  '2026-03-11T15:30:00'
]

const exampleCards: Record<string, [string, string][]> = {
  'service-engineering': [
    ['Was ist ein Service?', 'Eine Leistung, die einen konkreten Bedarf erfüllt.'],
    ['Was zeigt ein Service Blueprint?', 'Er zeigt den Serviceablauf aus Kundensicht und die internen Prozesse dahinter.'],
    ['Was ist ein Touchpoint?', 'Ein Kontaktpunkt zwischen Kundschaft und Anbieter.'],
    ['Wofür steht SLA?', 'Service Level Agreement, eine Vereinbarung über das Leistungsniveau.'],
    ['Was ist ein Service-Prototyp?', 'Ein vereinfachtes Modell, mit dem sich ein Service erproben lässt.']
  ],
  'geographie': [['Was ist Erosion?', 'Der Abtrag von Boden oder Gestein durch Wasser, Wind oder Eis.']],
  'mathematik': [['Was beschreibt die Ableitung?', 'Die momentane Änderungsrate einer Funktion.']]
}

function createWorkspace(courseId: string): CourseWorkspace {
  const examples = Object.hasOwn(exampleCards, courseId) ? exampleCards[courseId]! : []
  const filenames = courseId === 'service-engineering'
    ? ['Vorlesung–Thema1', 'Vorlesung–Thema2', 'Vorlesung–Thema3', 'Altklausur–WS2025', 'Skript–SS2026']
    : []

  return {
    cards: examples.map(([question, answer], index) => ({
      id: `card-${index}`,
      date: sampleDates[index]!,
      name: `Karte ${index + 1}`,
      question,
      answer
    })),
    files: filenames.map((name, index) => ({
      id: `file-${index}`,
      date: sampleDates[index]!,
      name,
      type: 'PDF'
    })),
    uploadedFiles: {},
    messages: [{ role: 'assistant', text: 'Hallo! Stell mir eine Frage zu deinem Kurs.' }]
  }
}

export const useCourseWorkspaceStore = defineStore('course-workspace', {
  state: (): { workspaces: Partial<Record<string, CourseWorkspace>> } => ({
    workspaces: Object.fromEntries(
      courses.map(({ id }) => [`course:${id}`, createWorkspace(id)])
    )
  }),
  actions: {
    workspaceFor(courseId: string) {
      const key = `course:${courseId}`
      this.workspaces[key] ??= createWorkspace(courseId)
      return this.workspaces[key]
    }
  }
})
