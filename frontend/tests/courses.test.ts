import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { NuxtApp } from '#app'
import { useCoursesStore } from '~/stores/courses'

const fetchCourses = vi.fn<NuxtApp['$auth']['fetch']>()

beforeEach(() => {
  setActivePinia(createPinia())
  vi.stubGlobal('useNuxtApp', () => ({ $auth: { fetch: fetchCourses } }))
})

describe('courses store', () => {
  it('loads backend courses and adapts their IDs for routes', async () => {
    fetchCourses.mockResolvedValue([
      { id: 42, name: 'Service Engineering', courseNumber: '258.401', semester: 'WS 2026/27' }
    ])
    const store = useCoursesStore()

    await Promise.all([store.loadCourses(), store.loadCourses()])

    expect(fetchCourses).toHaveBeenCalledTimes(1)
    expect(fetchCourses).toHaveBeenCalledWith('/api/courses')
    expect(store.courses).toEqual([
      { id: '42', name: 'Service Engineering', icon: 'i-lucide-book-open' }
    ])
    expect(store.status).toBe('loaded')
  })

  it('represents an empty backend list as a loaded empty state', async () => {
    fetchCourses.mockResolvedValue([])
    const store = useCoursesStore()

    await store.loadCourses()

    expect(store.courses).toEqual([])
    expect(store.status).toBe('loaded')
  })

  it('reports a fetch failure and allows retrying', async () => {
    fetchCourses
      .mockRejectedValueOnce(new Error('API unavailable'))
      .mockResolvedValueOnce([{ id: 7, name: 'Mathematik' }])
    const store = useCoursesStore()

    await store.loadCourses()
    expect(store.status).toBe('error')
    expect(store.error).toContain('Kurse konnten nicht geladen werden')

    await store.loadCourses()
    expect(store.status).toBe('loaded')
    expect(store.courses[0]?.id).toBe('7')
  })
})
