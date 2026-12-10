import { randomUUID } from 'node:crypto'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  findQuoteRequestStatus,
  findSiteEvaluations,
  insertActiveSubcontractor,
  insertSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { expect, test } from '../../fixtures/site-evaluation-pages'

const DAY_MS = 24 * 60 * 60 * 1000
const HOUR_MS = 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000

const quoteRequestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), subcontractorEmails.splice(0))
})

// The value a datetime-local field holds, in the local time of the browser
function localInputValue(date: Date): string {
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function futureMorning(daysAhead: number): Date {
  const date = new Date(Date.now() + daysAhead * DAY_MS)
  date.setHours(10, 0, 0, 0)
  return date
}

async function newRequest(label: string): Promise<{ id: string, name: string }> {
  const request = buildSubmittedQuoteRequest(label, new Date())
  quoteRequestEmails.push(request.email)
  return { id: await insertQuoteRequest(request), name: request.name }
}

async function activeSubcontractor(): Promise<{ id: number, name: string }> {
  const unique = randomUUID()
  const name = `E2E Sous-traitant ${unique.slice(0, 8)}`
  const email = `e2e-subcontractor-${unique}@example.com`
  subcontractorEmails.push(email)
  return { id: await insertActiveSubcontractor(name, email), name }
}

test('the Owner assigns a new request to a Subcontractor and a date, and the request leaves the new list', async ({
  page, newQuoteRequestsPage, assignPage,
}) => {
  const request = await newRequest('assign')
  const subcontractor = await activeSubcontractor()
  const startsAt = futureMorning(30)

  await newQuoteRequestsPage.open()
  await newQuoteRequestsPage.rowFor(request.name).getByRole('link', { name: 'Assigner une évaluation' }).click()
  await expect(page.getByRole('heading', { level: 3, name: request.name })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })

  await assignPage.assign(subcontractor.name, localInputValue(startsAt))

  await expect(assignPage.success).toContainText('Évaluation assignée', { timeout: LOAD_TIMEOUT_MS })
  await expect(assignPage.success).toContainText(subcontractor.name)
  expect(await findQuoteRequestStatus(request.id)).toBe('EVALUATION_SCHEDULED')
  const [saved] = await findSiteEvaluations(request.id)
  expect(saved?.subcontractor_id).toBe(subcontractor.id)
  expect(new Date(saved?.starts_at ?? '').getTime()).toBe(startsAt.getTime())

  await page.getByRole('link', { name: 'Retour aux nouvelles demandes' }).first().click()
  await expect(newQuoteRequestsPage.rows.first().or(newQuoteRequestsPage.emptyNotice)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(newQuoteRequestsPage.rowFor(request.name)).toHaveCount(0)
})

test('a date in the past is refused and nothing is saved', async ({ assignPage }) => {
  const request = await newRequest('past')
  const subcontractor = await activeSubcontractor()

  await assignPage.goto(request.id)
  await assignPage.assign(subcontractor.name, localInputValue(new Date(Date.now() - DAY_MS)))

  await expect(assignPage.startsAtError).toHaveText('Choisissez une date et une heure à venir.')
  await expect(assignPage.success).toHaveCount(0)
  expect(await findQuoteRequestStatus(request.id)).toBe('SUBMITTED')
  expect(await findSiteEvaluations(request.id)).toHaveLength(0)
})

test('a Subcontractor already booked at that time is refused with a warning', async ({ assignPage }) => {
  const booked = await newRequest('booked')
  const request = await newRequest('conflict')
  const subcontractor = await activeSubcontractor()
  const bookedAt = futureMorning(31)
  await insertSiteEvaluation(booked.id, subcontractor.id, bookedAt, new Date(bookedAt.getTime() + 2 * HOUR_MS))

  await assignPage.goto(request.id)
  await assignPage.assign(subcontractor.name, localInputValue(new Date(bookedAt.getTime() + HOUR_MS)))

  await expect(assignPage.subcontractorError).toContainText('déjà une évaluation à ce moment-là', {
    timeout: LOAD_TIMEOUT_MS,
  })
  await expect(assignPage.success).toHaveCount(0)
  expect(await findQuoteRequestStatus(request.id)).toBe('SUBMITTED')
  expect(await findSiteEvaluations(request.id)).toHaveLength(0)
})
