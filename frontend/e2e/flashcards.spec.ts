import { fileURLToPath } from 'node:url'
import { expect, test, type Page } from '@playwright/test'

const course = { id: 42, name: 'Service Engineering' }
const overview = `/#/courses/${course.id}/flashcards`
const documentsPath = `/api/courses/${course.id}/documents`
const samplePdf = fileURLToPath(new URL('./fixtures/lecture.pdf', import.meta.url))
const lecture = { id: 8, fileName: 'lecture.pdf', uploadedAt: '2026-12-14T10:00:00' }
const notes = { ...lecture, id: 9, fileName: 'Notes.pdf' }
const exercises = { ...lecture, id: 10, fileName: 'Exercises.pdf' }
const cards = [
  { id: 1, question: 'Was ist ein Touchpoint?', answer: 'Ein Kontaktpunkt.', createdAt: '2026-12-14T10:01:00' },
  { id: 2, question: 'Was zeigt ein Service Blueprint?', answer: 'Den Ablauf einer Dienstleistung.', createdAt: '2026-12-14T10:01:00' }
] as const
const corsHeaders = {
  'access-control-allow-origin': '*',
  'access-control-allow-methods': 'GET, POST, OPTIONS',
  'access-control-allow-headers': 'authorization, content-type'
}

async function mockCourse(page: Page, documents: typeof lecture[], decks: Map<number, typeof cards>, failingId?: number) {
  let generationUnavailable = false
  await page.route('**/_fonts/**', route => route.abort())
  // Keep the app's sign-in and reload redirects while replacing the identity provider.
  await page.route(url => url.pathname.endsWith('/protocol/openid-connect/auth'), (route) => {
    const { searchParams } = new URL(route.request().url())
    const redirectUri = searchParams.get('redirect_uri')
    const state = searchParams.get('state')
    if (!redirectUri || !state) throw new Error('Mock Keycloak authorization requires redirect_uri and state')

    const callback = new URL(redirectUri)
    callback.searchParams.set('state', state)
    callback.searchParams.set('code', 'sample-code')
    return route.fulfill({ status: 302, headers: { location: callback.href } })
  })
  await page.route(url => url.pathname.endsWith('/protocol/openid-connect/token'), async (route) => {
    const request = route.request()
    const headers = {
      ...corsHeaders,
      'access-control-allow-origin': await request.headerValue('origin') ?? 'null',
      'access-control-allow-credentials': 'true'
    }
    if (request.method() === 'OPTIONS') return route.fulfill({ status: 204, headers })

    const claims = Buffer.from(JSON.stringify({ sub: 'sample-user', iat: 1760000000, exp: 1760003600 })).toString('base64url')
    return route.fulfill({ headers, json: { access_token: `e30.${claims}.sample` } })
  })

  await page.route(url => url.pathname.startsWith('/api/'), (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    const method = request.method()
    const respond = (json: unknown, status = 200) => route.fulfill({ status, headers: corsHeaders, json })

    if (method === 'OPTIONS') return route.fulfill({ status: 204, headers: corsHeaders })
    if (path === '/api/users/me') return respond({ id: 1, username: 'sandy' })
    if (path === '/api/courses') return respond([course])
    if (path === documentsPath && method === 'POST') {
      expect(request.headers()['content-type']).toMatch(/^multipart\/form-data; boundary=/)
      documents.push(lecture)
      return respond(lecture, 201)
    }
    if (path === documentsPath) return respond(documents)

    const document = documents.find(({ id }) =>
      path === `${documentsPath}/${id}` || path === `${documentsPath}/${id}/flashcards`
    )
    if (!document) return respond({}, 404)
    if (path === `${documentsPath}/${document.id}`) return respond(document)
    if (method === 'POST') {
      if (decks.has(document.id)) return respond({}, 409)
      if (generationUnavailable) {
        generationUnavailable = false
        return respond({}, 503)
      }
      // Route handlers stay registered on the Playwright page across navigation and reload.
      decks.set(document.id, cards)
      return respond(cards, 201)
    }
    if (document.id === failingId) return respond({}, 503)
    return respond(decks.get(document.id) ?? [])
  })

  return {
    failNextGeneration() {
      generationUnavailable = true
    },
    restoreDeck() {
      failingId = undefined
    }
  }
}

async function openDocumentPicker(page: Page) {
  await page.getByRole('button', { name: 'Karteikarten erstellen', exact: true }).click()
  await page.getByRole('combobox').click()
}

test.use({ reducedMotion: 'reduce' })

test('generates a deck from a sample PDF and studies it after reloading', async ({ page }) => {
  await mockCourse(page, [], new Map())
  await page.goto(`/#/courses/${course.id}/documents`)
  await page.locator('input[type="file"]').setInputFiles(samplePdf)
  await page.getByRole('button', { name: 'Dokument hochladen' }).click()
  await expect(page.getByText('Dokument wurde hochgeladen.')).toBeVisible()

  await page.getByRole('link', { name: 'Karteikarten', exact: true }).click()
  await openDocumentPicker(page)
  await page.getByRole('option', { name: 'lecture', exact: true }).click()
  await page.getByRole('button', { name: 'Karteikarten generieren' }).click()
  await expect(page.getByText('Karteikarten wurden erstellt.')).toBeVisible()

  await page.reload()
  const study = page.getByRole('link', { name: 'Set lernen' })
  await expect(study).toBeVisible()
  const deckReads: string[] = []
  page.on('request', (request) => {
    const path = new URL(request.url()).pathname
    if (request.method() === 'GET' && path.startsWith(`${documentsPath}/`)) deckReads.push(path)
  })
  await study.click()
  await expect(page).toHaveURL(`${overview}/${lecture.id}/learn`)
  await expect(page.getByText('Karte 1 von 2', { exact: true })).toBeVisible()
  expect(deckReads).toEqual([])
  await expect(page.getByText(cards[0].answer, { exact: true })).toHaveCount(0)
  await page.getByRole('button', { name: `Frage. ${cards[0].question} Karte umdrehen.`, exact: true }).click()
  await expect(page.getByText(cards[0].answer, { exact: true })).toBeVisible()

  await page.getByRole('button', { name: 'Next', exact: true }).click()
  await expect(page.getByText('Karte 2 von 2', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: `Frage. ${cards[1].question} Karte umdrehen.`, exact: true })).toBeVisible()
  await expect(page.getByText(cards[1].answer, { exact: true })).toHaveCount(0)
})

test('opens a healthy deck and generates from an empty PDF while another deck is unavailable', async ({ page }) => {
  const { restoreDeck } = await mockCourse(page, [lecture, notes, exercises], new Map([[lecture.id, cards]]), notes.id)
  await page.goto(overview)
  const unavailable = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Notes', exact: true }) })
  await expect(unavailable.getByRole('alert')).toHaveText('Karteikarten konnten nicht geladen werden.')

  await openDocumentPicker(page)
  await expect(page.getByRole('option', { name: 'Notes', exact: true })).toHaveCount(0)
  await page.getByRole('option', { name: 'Exercises', exact: true }).click()
  await page.getByRole('button', { name: 'Karteikarten generieren' }).click()
  await expect(page.getByText('Karteikarten wurden erstellt.')).toBeVisible()
  await expect(unavailable.getByRole('alert')).toBeVisible()

  const healthyDeck = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'lecture', exact: true }) })
  await healthyDeck.getByRole('link', { name: 'Set lernen' }).click()
  await expect(page).toHaveURL(`${overview}/${lecture.id}/learn`)
  await expect(page.getByText('Karte 1 von 2', { exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'Zur Karteikartenübersicht' }).click()
  await expect(unavailable.getByRole('alert')).toBeVisible()

  restoreDeck()
  await unavailable.getByRole('button', { name: 'Erneut versuchen', exact: true }).click()
  await expect(unavailable).toHaveCount(0)
  await expect(healthyDeck.getByRole('link', { name: 'Set lernen' })).toBeVisible()
  await openDocumentPicker(page)
  await expect(page.getByRole('option', { name: 'Notes', exact: true })).toBeVisible()
})

test('retries flashcard generation from the same PDF after a temporary failure', async ({ page }) => {
  const { failNextGeneration } = await mockCourse(page, [lecture], new Map())
  failNextGeneration()
  await page.goto(overview)
  await page.getByRole('button', { name: 'Karteikarten erstellen', exact: true }).click()

  const dialog = page.getByRole('dialog', { name: 'Karteikarten erstellen', exact: true })
  const generate = dialog.getByRole('button', { name: 'Karteikarten generieren', exact: true })
  await expect(generate).toBeDisabled()
  await dialog.getByRole('combobox').click()
  await page.getByRole('option', { name: 'lecture', exact: true }).click()
  await generate.click()
  await expect(dialog.getByRole('alert')).toHaveText('Karteikarten konnten nicht erstellt werden. Bitte versuche es erneut.')
  await expect(dialog.getByRole('combobox')).toHaveText('lecture')
  await expect(generate).toBeEnabled()

  await generate.click()
  await expect(dialog).toBeHidden()
  await expect(page.getByText('Karteikarten wurden erstellt.', { exact: true })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Set lernen' })).toBeVisible()
})

test('loads the existing deck when another request finishes generation first', async ({ page }) => {
  const decks = new Map<number, typeof cards>()
  await mockCourse(page, [lecture], decks)
  await page.goto(overview)
  await openDocumentPicker(page)
  await page.getByRole('option', { name: 'lecture', exact: true }).click()

  // A second request saved the deck after this page had already listed the PDF as empty.
  decks.set(lecture.id, cards)
  await page.getByRole('button', { name: 'Karteikarten generieren', exact: true }).click()
  await expect(page.getByText('Die vorhandenen Karteikarten wurden geladen.', { exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'Set lernen' }).click()
  await expect(page).toHaveURL(`${overview}/${lecture.id}/learn`)
  await expect(page.getByText('Karte 1 von 2', { exact: true })).toBeVisible()
})

test('flips and navigates a deck with the keyboard without going past either end', async ({ page }) => {
  await mockCourse(page, [lecture], new Map([[lecture.id, cards]]))
  await page.goto(`${overview}/${lecture.id}/learn`)

  const flip = page.getByRole('button', { name: /Karte umdrehen\.$/ })
  const progress = page.getByRole('navigation', { name: 'Karten wechseln' }).getByRole('status')
  await expect(page.getByRole('button', { name: 'Back', exact: true })).toBeDisabled()
  await flip.focus()
  await page.keyboard.press('ArrowLeft')
  await expect(progress).toHaveText('Karte 1 von 2')
  await page.keyboard.press('Space')
  await expect(flip).toHaveAccessibleName(`Antwort. ${cards[0].answer} Karte umdrehen.`)

  await page.keyboard.press('ArrowRight')
  await expect(progress).toHaveText('Karte 2 von 2')
  await expect(flip).toHaveAccessibleName(`Frage. ${cards[1].question} Karte umdrehen.`)
  await expect(page.getByRole('button', { name: 'Next', exact: true })).toBeDisabled()
  await page.keyboard.press('ArrowRight')
  await expect(progress).toHaveText('Karte 2 von 2')

  await page.keyboard.press('ArrowLeft')
  await expect(progress).toHaveText('Karte 1 von 2')
  await expect(flip).toHaveAccessibleName(`Frage. ${cards[0].question} Karte umdrehen.`)
})
