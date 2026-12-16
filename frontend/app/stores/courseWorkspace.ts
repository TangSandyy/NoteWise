import { defineStore } from 'pinia'

interface Message {
  role: 'assistant' | 'user'
  text: string
}

interface CourseWorkspace {
  messages: Message[]
}

export const useCourseWorkspaceStore = defineStore('course-workspace', {
  state: (): { workspaces: Partial<Record<string, CourseWorkspace>> } => ({
    workspaces: {}
  }),
  actions: {
    // Reuse the course's workspace across pages, creating it on first access.
    workspaceFor(courseId: string) {
      const key = `course:${courseId}`
      this.workspaces[key] ??= {
        messages: [{ role: 'assistant', text: 'Hallo! Stell mir eine Frage zu deinem Kurs.' }]
      }
      return this.workspaces[key]
    }
  }
})
