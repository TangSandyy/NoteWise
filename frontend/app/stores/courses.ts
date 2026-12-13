import { defineStore } from 'pinia'

export interface Course {
  id: string
  name: string
  icon: string
}

interface CourseResponse {
  id: number
  name: string
}

type CoursesStatus = 'idle' | 'loading' | 'loaded' | 'error'

// Validate a backend course and convert its ID to a string for routing.
function adaptCourse(response: CourseResponse): Course {
  if (!Number.isSafeInteger(response.id) || response.id <= 0 || !response.name?.trim()) {
    throw new Error('Invalid course response')
  }

  return {
    id: String(response.id),
    name: response.name.trim(),
    icon: 'i-lucide-book-open'
  }
}

// Validate the course list and reject duplicate IDs.
function adaptCourses(response: unknown): Course[] {
  if (!Array.isArray(response)) throw new Error('Invalid course response')

  const courses = response.map(adaptCourse)
  if (new Set(courses.map(course => course.id)).size !== courses.length) {
    throw new Error('Duplicate course IDs')
  }

  return courses
}

const requests = new WeakMap<object, Promise<void>>()

export const useCoursesStore = defineStore('courses', {
  state: (): { courses: Course[], status: CoursesStatus, error: string } => ({
    courses: [],
    status: 'idle',
    error: ''
  }),
  actions: {
    // Load and cache courses, sharing any in-flight request across callers.
    loadCourses() {
      if (this.status === 'loaded') return Promise.resolve()
      const currentRequest = requests.get(this)
      if (currentRequest) return currentRequest

      this.status = 'loading'
      this.error = ''
      const request = (async () => {
        try {
          const response = await useNuxtApp().$auth.fetch<CourseResponse[]>('/api/courses')
          this.courses = adaptCourses(response)
          this.status = 'loaded'
        } catch {
          this.courses = []
          this.status = 'error'
          this.error = 'Kurse konnten nicht geladen werden. Bitte versuche es erneut.'
        } finally {
          requests.delete(this)
        }
      })()
      requests.set(this, request)
      return request
    }
  }
})
