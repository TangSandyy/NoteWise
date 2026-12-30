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

export interface CreateCourseInput {
  name: string
  courseNumber?: string
  semester?: string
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
    },

    // Create a course for the current user and add it to the cached list.
    async createCourse(input: CreateCourseInput) {
      const response = await useNuxtApp().$auth.fetch<CourseResponse>('/api/courses', {
        method: 'POST',
        body: {
          name: input.name.trim(),
          courseNumber: input.courseNumber?.trim() || null,
          semester: input.semester?.trim() || null
        }
      })
      const course = adaptCourse(response)

      if (this.status === 'loaded') {
        this.courses = [...this.courses, course]
      } else {
        // The list is not loaded (yet), so fetch it fresh including the new course.
        this.status = 'idle'
        void this.loadCourses()
      }

      return course
    },

    // Delete a course (incl. its documents and flashcards) and remove it from the cached list.
    async deleteCourse(courseId: Course['id']) {
      await useNuxtApp().$auth.fetch(`/api/courses/${encodeURIComponent(courseId)}`, {
        method: 'DELETE'
      })
      this.courses = this.courses.filter(course => course.id !== courseId)
    }
  }
})
