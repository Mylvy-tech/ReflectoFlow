import { randomUUID } from 'node:crypto'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  findNotifications,
  findQuoteRequestStatus,
  findSiteEvaluations,
  insertActiveSubcontractor,
  insertSiteEvaluation,
  scheduleSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { expect, test } from '../../fixtures/site-evaluation-pages'
import { frenchTime } from '../../page-objects/pages/assign-site-evaluation.page'

const DAY_MS = 24 * 60 * 60 * 1000
const HOUR_MS = 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000

test.use({ locale: 'de-DE' })

const quoteRequestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), subcontractorEmails.splice(0))
})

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
  startsAt.setHours(15, 40)

  await newQuoteRequestsPage.open()
  await newQuoteRequestsPage.rowFor(request.name).getByRole('link', { name: 'Assigner une évaluation' }).click()
  await expect(page.getByRole('heading', { level: 3, name: request.name })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })

  const day = String(startsAt.getDate()).padStart(2, '0')
  const monthNumber = String(startsAt.getMonth() + 1).padStart(2, '0')
  await expect(assignPage.date).toHaveAttribute('placeholder', 'JJ-MM-AAAA')
  await assignPage.date.fill(`${day}-${monthNumber}-${startsAt.getFullYear()}`)
  await assignPage.time.fill('15 h 40')
  await assignPage.calendarToggle.press('Enter')
  const selectedDay = assignPage.calendar.locator('[aria-selected="true"] button')
  await expect(selectedDay).toBeFocused()
  await page.keyboard.press('ArrowRight')
  await expect(selectedDay).not.toBeFocused()
  await expect(assignPage.calendar.locator('button[tabindex="0"]')).toBeFocused()
  await page.keyboard.press('ArrowLeft')
  await expect(selectedDay).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(assignPage.calendarToggle).toBeFocused()
  await expect(assignPage.calendar).toHaveCount(0)
  await assignPage.calendarToggle.click()
  const month = (locale: string) => new Intl.DateTimeFormat(locale, { month: 'long', year: 'numeric' }).format(startsAt)
  await expect(assignPage.calendar.getByRole('grid', { name: month('fr-CA') })).toBeVisible()
  await expect(assignPage.calendar.getByRole('columnheader', { name: 'dim.' })).toBeVisible()
  await assignPage.calendar.getByRole('combobox', { name: 'Année' }).selectOption('other')
  await assignPage.calendar.getByRole('spinbutton', { name: 'Année' }).press('Enter')
  await expect(assignPage.subcontractorError).toHaveCount(0)

  await page.getByRole('button', { name: 'Passer à l’anglais' }).click()
  await expect(assignPage.calendar.getByRole('grid', { name: month('en-CA') })).toBeVisible()
  await expect(assignPage.calendar.getByRole('columnheader', { name: 'Sun' })).toBeVisible()
  await expect(assignPage.date).toHaveValue(new Intl.DateTimeFormat('en-CA', { dateStyle: 'long' }).format(startsAt))
  await expect(assignPage.date).toHaveAttribute('placeholder', 'DD-MM-YYYY')
  await expect(assignPage.time).toHaveValue('3:40 p.m.')
  await expect(assignPage.calendar.locator('[aria-selected="true"] button')).toHaveText(String(startsAt.getDate()))
  await page.getByRole('button', { name: 'Switch to French' }).click()
  await expect(assignPage.time).toHaveValue('15 h 40')
  await assignPage.calendarToggle.click()
  await page.getByRole('radio', { name: subcontractor.name }).check()
  await assignPage.submitButton.click()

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

test('a start time earlier today is refused and nothing is saved', async ({ page, assignPage }) => {
  const request = await newRequest('past')
  const subcontractor = await activeSubcontractor()
  const startsAt = futureMorning(0)
  const noon = new Date(startsAt)
  noon.setHours(12)
  await page.clock.setFixedTime(noon)

  await assignPage.goto(request.id)
  await assignPage.assign(subcontractor.name, startsAt)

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
  await assignPage.assign(subcontractor.name, new Date(bookedAt.getTime() + HOUR_MS))

  await expect(assignPage.subcontractorError).toContainText('déjà une évaluation à ce moment-là', {
    timeout: LOAD_TIMEOUT_MS,
  })
  await expect(assignPage.success).toHaveCount(0)
  expect(await findQuoteRequestStatus(request.id)).toBe('SUBMITTED')
  expect(await findSiteEvaluations(request.id)).toHaveLength(0)
})

test('the Owner gives a scheduled evaluation to another Subcontractor, and the former one is notified', async ({
  page, scheduledPage, assignPage,
}) => {
  const request = await newRequest('change')
  const former = await activeSubcontractor()
  const next = await activeSubcontractor()
  const startsAt = futureMorning(32)
  const evaluationId = await scheduleSiteEvaluation(request.id, former.id, startsAt, new Date(startsAt.getTime() + 2 * HOUR_MS))

  await scheduledPage.open()
  await scheduledPage.rowFor(request.name).getByRole('link', { name: 'Modifier' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Modifier l’évaluation' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(page.getByRole('radio', { name: former.name })).toBeChecked()
  await expect(assignPage.date).toHaveValue(new Intl.DateTimeFormat('fr-CA', { dateStyle: 'long' }).format(startsAt))
  await expect(assignPage.time).toHaveValue(frenchTime(startsAt))

  await page.getByRole('radio', { name: next.name }).check()
  await assignPage.submitButton.click()

  await expect(assignPage.success).toContainText('Évaluation modifiée', { timeout: LOAD_TIMEOUT_MS })
  await expect(assignPage.success).toContainText(next.name)
  const [saved] = await findSiteEvaluations(request.id)
  expect(saved?.subcontractor_id).toBe(next.id)
  expect((await findNotifications(former.id, evaluationId)).map((notification) => notification.kind)).toEqual(['REASSIGNED'])
  expect(await findNotifications(next.id, evaluationId)).toEqual([])
})

