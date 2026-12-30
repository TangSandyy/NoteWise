import { expect, test, type Page } from '@playwright/test'
import { corsHeaders, mockKeycloak } from './mock-auth'

const courses = [
  { id: 1, name: 'Mathematik' },
  { id: 2, name: 'Physik' }
]
const documentsByCourse = new Map([
  [1, [{ id: 11, fileName: 'Analysis.pdf', uploadedAt: '2026-12-14T10:00:00' }]],
  [2, [{ id: 21, fileName: 'Mechanik.pdf', uploadedAt: '2026-12-14T10:00:00' }]]
])
const cardsByDocument = new Map([
  [11, [{ id: 1, question: 'Was ist eine Ableitung?', answer: 'Steigung.', createdAt: '2026-12-14T10:01:00' }]],
  [21, [{ id: 2, question: 'Was ist Kraft?', answer: 'Masse mal Beschleunigung.', createdAt: '2026-12-14T10:01:00' }]]
])
async function mockBackend(page: Page) {
  await mockKeycloak(page)
  await page.route(url => url.pathname.startsWith('/api/'), async (route) => {
    await new Promise(resolve => setTimeout(resolve, 400))
    const request = route.request()
    const path = new URL(request.url()).pathname
    const respond = (json: unknown, status = 200) => route.fulfill({ status, headers: corsHeaders, json })
    if (request.method() === 'OPTIONS') return route.fulfill({ status: 204, headers: corsHeaders })
    if (path === '/api/users/me') return respond({ id: 1, username: 'sandy' })
    if (path === '/api/courses') return respond(courses)

    const match = path.match(/^\/api\/courses\/(\d+)\/documents(?:\/(\d+))?(\/flashcards)?$/)
    if (!match) return respond({}, 404)
    const documents = documentsByCourse.get(Number(match[1])) ?? []
    if (!match[2]) return respond(documents)
    const document = documents.find(({ id }) => id === Number(match[2]))
    if (!document) return respond({}, 404)
    return respond(match[3] ? cardsByDocument.get(document.id) ?? [] : document)
  })
}

async function switchCourse(page: Page, name: string) {
  await page.getByRole('button', { name: /^Kurs wechseln/ }).click()
  await page.getByRole('menuitem', { name, exact: true }).click()
}

test.use({ reducedMotion: 'reduce' })

test('loads the flashcards of the selected course after switching', async ({ page }) => {
  await mockBackend(page)
  await page.goto('/#/courses/1/flashcards')
  await expect(page.getByRole('heading', { name: 'Analysis', exact: true })).toBeVisible()

  await switchCourse(page, 'Physik')
  await expect(page).toHaveURL('/#/courses/2/flashcards')
  await expect(page.getByRole('heading', { name: 'Mechanik', exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Analysis', exact: true })).toHaveCount(0)

  await page.getByRole('link', { name: 'Set lernen' }).click()
  await expect(page.getByRole('button', { name: /Was ist Kraft\?/ })).toBeVisible()

  await switchCourse(page, 'Mathematik')
  await expect(page.getByRole('heading', { name: 'Analysis', exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Mechanik', exact: true })).toHaveCount(0)
})

test('loads the documents of the selected course after switching', async ({ page }) => {
  await mockBackend(page)
  await page.goto('/#/courses/1/documents')
  await expect(page.getByRole('cell', { name: 'Analysis', exact: true })).toBeVisible()

  await switchCourse(page, 'Physik')
  await expect(page).toHaveURL('/#/courses/2/documents')
  await expect(page.getByRole('cell', { name: 'Mechanik', exact: true })).toBeVisible()
  await expect(page.getByRole('cell', { name: 'Analysis', exact: true })).toHaveCount(0)
})
