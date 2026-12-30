import { execFile } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { expect, test, type APIResponse, type Page, type Response } from '@playwright/test'

// These tests run against the real local stack (backend, Keycloak and PostgreSQL).
const frontendUrl = 'http://localhost:3000'
const apiUrl = new URL(process.env.NUXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8080').origin
const keycloakUrl = 'http://localhost:8180'
const coursesUrl = `${apiUrl}/api/courses`
const backendDir = fileURLToPath(new URL('../../backend/', import.meta.url))
const readablePdf = fileURLToPath(new URL('./fixtures/lecture.pdf', import.meta.url))

type UploadFile = Parameters<Page['setInputFiles']>[1]

// Sign in through Keycloak and return the API authorization header of the session.
async function signIn(page: Page) {
  await page.route('**/_fonts/**', route => route.abort())
  await page.goto(frontendUrl, { waitUntil: 'domcontentloaded' })
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await page.waitForURL(`${keycloakUrl}/realms/notewise/**`)
  await page.locator('#username').fill(process.env.E2E_USERNAME ?? 'sandy')
  await page.locator('#password').fill(process.env.E2E_PASSWORD ?? 'test')

  const [profile] = await Promise.all([
    page.waitForResponse(response => response.url() === `${apiUrl}/api/users/me`),
    page.locator('#kc-login').click()
  ])
  expect(profile.status(), 'Loading the local test account').toBe(200)
  await page.waitForURL('**/#/dashboard')

  const authorization = await profile.request().headerValue('authorization')
  if (!authorization) throw new Error('The profile request is missing its authorization header')
  return { Authorization: authorization }
}

// Create a fresh course for the test through the API.
async function createCourse(page: Page, headers: Record<string, string>) {
  const course = await page.request.post(coursesUrl, {
    headers,
    data: { name: `Playwright upload ${randomUUID()}` }
  })
  expect(course.status(), 'Creating the test course').toBe(201)
  const { id } = await course.json() as { id: number }
  expect(Number.isSafeInteger(id) && id > 0).toBe(true)
  return id
}

// Upload the file through the documents page and return the backend response.
async function uploadPdf(page: Page, courseId: number, file: UploadFile) {
  await page.goto(`${frontendUrl}/#/courses/${courseId}/documents`)
  // Reload the course list after creating the test course through the API.
  await page.reload({ waitUntil: 'domcontentloaded' })
  const upload = page.getByRole('button', { name: 'Dokument hochladen', exact: true })
  await expect(upload).toBeDisabled()
  await page.locator('input[type="file"]').setInputFiles(file)
  await expect(upload).toBeEnabled()

  const documentsUrl = `${coursesUrl}/${courseId}/documents`
  const [response] = await Promise.all([
    page.waitForResponse(response => response.url() === documentsUrl && response.request().method() === 'POST', {
      timeout: 12_000
    }),
    upload.click()
  ])
  return response
}

function queryPostgres(sql: string) {
  return new Promise<string>((resolve, reject) => {
    execFile('docker', [
      'compose', 'exec', '-T', 'postgres', 'psql', '-XAt', '-v', 'ON_ERROR_STOP=1',
      '-U', 'notewise', '-d', 'notewise', '-c', sql
    ], { cwd: backendDir, timeout: 10_000 }, (error, stdout) => {
      if (error) {
        reject(error)
        return
      }
      resolve(stdout.trim())
    })
  })
}

// Run the test in its own course and always delete the course afterwards.
async function withTestCourse(page: Page, run: (courseId: number) => Promise<void>) {
  const headers = await signIn(page)
  const courseId = await createCourse(page, headers)
  try {
    await run(courseId)
  } finally {
    const deleted: APIResponse = await page.request.delete(`${coursesUrl}/${courseId}`, { headers, timeout: 10_000 })
    expect(deleted.status(), `Deleting test course ${courseId}`).toBe(204)
  }
}

test('uploads a readable PDF and saves its extracted text', async ({ page }) => {
  await withTestCourse(page, async (courseId) => {
    const response: Response = await uploadPdf(page, courseId, readablePdf)
    expect(response.status(), 'Uploading the test PDF').toBe(201)

    const { id, fileName } = await response.json() as { id: number, fileName: string }
    expect(fileName).toBe('lecture.pdf')
    expect(Number.isSafeInteger(id) && id > 0).toBe(true)
    await expect(page.getByText('Dokument wurde hochgeladen.', { exact: true })).toBeVisible()
    await expect(page.getByRole('cell', { name: 'lecture', exact: true })).toBeVisible()

    // noinspection SqlNoDataSourceInspection,SqlResolve
    const content = await queryPostgres(`SELECT content FROM public.study_document WHERE id = ${id} AND course_id = ${courseId}`)
    expect(content).toContain('NoteWise Playwright upload fixture')
  })
})

test('rejects an unreadable PDF and leaves the course empty', async ({ page }) => {
  await withTestCourse(page, async (courseId) => {
    const response = await uploadPdf(page, courseId, {
      name: 'unreadable.pdf',
      mimeType: 'application/pdf',
      buffer: Buffer.from('%PDF-1.4\n')
    })
    expect(response.status(), 'Uploading the test PDF').toBe(422)

    await expect(page.getByRole('alert')).toHaveText('Dokument konnte nicht hochgeladen werden. Bitte versuche es erneut.')
    await expect(page.getByRole('cell', { name: 'unreadable', exact: true })).toHaveCount(0)
    // noinspection SqlNoDataSourceInspection,SqlResolve
    expect(await queryPostgres(`SELECT count(*) FROM public.study_document WHERE course_id = ${courseId}`)).toBe('0')
  })
})
