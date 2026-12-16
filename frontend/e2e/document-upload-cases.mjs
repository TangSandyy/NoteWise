import { execFile } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { expect } from '@playwright/test'

export const frontendUrl = 'http://localhost:3000'
export const apiUrl = new URL(process.env.NUXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8080').origin
export const keycloakUrl = 'http://localhost:8180'

const coursesUrl = `${apiUrl}/api/courses`
const backendDir = fileURLToPath(new URL('../../backend/', import.meta.url))
const readablePdf = fileURLToPath(new URL('./fixtures/lecture.pdf', import.meta.url))

export const uploadCases = {
  readable: {
    title: 'uploads a readable PDF and saves its extracted text',
    file: readablePdf,
    status: 201,
    async verify(page, response, courseId) {
      const { id, fileName } = await response.json()
      expect(fileName).toBe('lecture.pdf')
      expect(Number.isSafeInteger(id) && id > 0).toBe(true)
      await expect(page.getByText('Dokument wurde hochgeladen.', { exact: true })).toBeVisible()
      await expect(page.getByRole('cell', { name: 'lecture', exact: true })).toBeVisible()

      const content = await queryPostgres(`SELECT content FROM public.study_document WHERE id = ${id} AND course_id = ${courseId}`)
      expect(content).toContain('NoteWise Playwright upload fixture')
    }
  },
  unreadable: {
    title: 'rejects an unreadable PDF and leaves the course empty',
    file: {
      name: 'unreadable.pdf',
      mimeType: 'application/pdf',
      buffer: Buffer.from('%PDF-1.4\n')
    },
    status: 422,
    async verify(page, _response, courseId) {
      await expect(page.getByRole('alert')).toHaveText('Dokument konnte nicht hochgeladen werden. Bitte versuche es erneut.')
      await expect(page.getByRole('cell', { name: 'unreadable', exact: true })).toHaveCount(0)
      expect(await queryPostgres(`SELECT count(*) FROM public.study_document WHERE course_id = ${courseId}`)).toBe('0')
    }
  }
}

export default function initMcpPage({ page }) {
  page.runNoteWiseUploadCase = key => runUploadCase(page, key)
}

export async function runUploadCase(page, key) {
  const { file, status, verify } = uploadCases[key]
  const headers = await signIn(page)
  const course = await page.request.post(coursesUrl, {
    headers,
    data: { name: `Playwright upload ${randomUUID()}` }
  })
  expect(course.status(), 'Creating the test course').toBe(201)
  const { id } = await course.json()
  expect(Number.isSafeInteger(id) && id > 0).toBe(true)

  try {
    const response = await uploadPdf(page, id, file)
    expect(response.status(), 'Uploading the test PDF').toBe(status)
    await verify(page, response, id)
  } finally {
    const deleted = await page.request.delete(`${coursesUrl}/${id}`, { headers, timeout: 10_000 })
    expect(deleted.status(), `Deleting test course ${id}`).toBe(204)
  }
}

async function signIn(page) {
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

async function uploadPdf(page, courseId, file) {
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

function queryPostgres(sql) {
  return new Promise((resolve, reject) => {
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
