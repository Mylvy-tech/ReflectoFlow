import { randomUUID } from 'node:crypto'
import { testLinkedSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  findNotifications,
  insertActiveSubcontractor,
  linkedSubcontractor,
  scheduleSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { expect, test } from '../../fixtures/subcontractor-pages'

const DAY_MS = 24 * 60 * 60 * 1000
const HOUR_MS = 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000

const quoteRequestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), subcontractorEmails.splice(0))
})

function freeMorning(): Date {
  const date = new Date(Date.now() + (100 + Math.floor(Math.random() * 5000)) * DAY_MS)
  date.setHours(10, 0, 0, 0)
  return date
}

async function scheduledFor(subcontractorId: number, label: string, startsAt: Date) {
  const unique = randomUUID().slice(0, 8)
  const request = { ...buildSubmittedQuoteRequest(label, new Date()), street: `${unique} Rue des Essais` }
  quoteRequestEmails.push(request.email)
  const quoteRequestId = await insertQuoteRequest(request)
  const id = await scheduleSiteEvaluation(quoteRequestId, subcontractorId, startsAt, new Date(startsAt.getTime() + 2 * HOUR_MS))
  return { id, name: request.name, street: request.street }
}

function me() {
  return linkedSubcontractor(testLinkedSubcontractor.name, testLinkedSubcontractor.email, testLinkedSubcontractor.clerkUserId)
}

async function otherSubcontractor() {
  const email = `e2e-other-${randomUUID()}@example.com`
  subcontractorEmails.push(email)
  return insertActiveSubcontractor(`E2E Autre ${email.slice(9, 17)}`, email)
}

test('the Subcontractor sees their site evaluations with the address and can call the client', async ({ myWorkPage }) => {
  const mine = await scheduledFor(await me(), 'mine', freeMorning())
  const notMine = await scheduledFor(await otherSubcontractor(), 'other', freeMorning())

  await myWorkPage.open()

  const item = myWorkPage.itemFor(mine.name)
  await expect(item).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(item).toContainText(`${mine.street}, Chambly, QC J3L 1A1`)
  await expect(item).toContainText('Évaluation de chantier')
  await expect(item.getByRole('link', { name: '514 555-1234' })).toHaveAttribute('href', 'tel:5145551234')
  await expect(myWorkPage.itemFor(notMine.name)).toHaveCount(0)
})

test('the Subcontractor is told when the Owner moves an evaluation, and can dismiss the notice', async ({
  page, request, myWorkPage,
}) => {
  const evaluation = await scheduledFor(await me(), 'moved', freeMorning())
  const subcontractorId = await me()

  const moved = await request.put(`${process.env.REFLECTOFLOW_TEST_API_URL}/api/owner/site-evaluations/${evaluation.id}`, {
    headers: { Authorization: 'Bearer ' + testCredentials.ownerToken, 'Accept-Language': 'fr' },
    data: { subcontractorId, startsAt: freeMorning().toISOString() },
  })
  expect(moved.status()).toBe(200)

  await myWorkPage.open()
  const notice = myWorkPage.notificationAt(evaluation.street)
  await expect(notice).toContainText('Évaluation déplacée', { timeout: LOAD_TIMEOUT_MS })
  await expect(notice).toContainText('Déplacée du')

  await notice.getByRole('button', { name: 'Masquer' }).click()
  await expect(notice).toHaveCount(0)
  const [saved] = await findNotifications(subcontractorId, evaluation.id)
  expect(saved?.kind).toBe('RESCHEDULED')
  expect(saved?.read_at).not.toBeNull()

  await page.reload()
  await expect(myWorkPage.itemFor(evaluation.name)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(myWorkPage.notificationAt(evaluation.street)).toHaveCount(0)
})

test('the Subcontractor opens the details of their evaluation, and loses access once it is reassigned', async ({
  page, request, myWorkPage,
}) => {
  const evaluation = await scheduledFor(await me(), 'details', freeMorning())

  await myWorkPage.open()
  await myWorkPage.itemFor(evaluation.name).getByRole('link', { name: 'Voir les détails' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Détails du travail' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(page.locator('[data-test="detail-card"]')).toContainText(evaluation.street)

  await page.reload()
  await expect(page.locator('[data-test="detail-card"]')).toContainText(evaluation.street, { timeout: LOAD_TIMEOUT_MS })

  const reassigned = await request.put(`${process.env.REFLECTOFLOW_TEST_API_URL}/api/owner/site-evaluations/${evaluation.id}`, {
    headers: { Authorization: 'Bearer ' + testCredentials.ownerToken, 'Accept-Language': 'fr' },
    data: { subcontractorId: await otherSubcontractor(), startsAt: freeMorning().toISOString() },
  })
  expect(reassigned.status()).toBe(200)

  await myWorkPage.openDetails(evaluation.id)
  await expect(page.locator('[data-test="detail-load-error"]'))
    .toContainText('ne vous est plus assignée', { timeout: LOAD_TIMEOUT_MS })
})

test('My work can be used by keyboard in French and in English', async ({ page, myWorkPage }) => {
  const evaluation = await scheduledFor(await me(), 'keyboard', freeMorning())

  await myWorkPage.open()
  await expect(myWorkPage.itemFor(evaluation.name)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  const skipLink = page.getByRole('link', { name: 'Aller au contenu principal' })
  await skipLink.focus()
  await expect(skipLink).toBeInViewport()
  await page.keyboard.press('Enter')
  await expect(page.locator('#subcontractor-content')).toBeFocused()

  await page.locator('.owner-language').focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('heading', { level: 1, name: 'My work' })).toBeVisible()
  const details = myWorkPage.itemFor(evaluation.name).getByRole('link', { name: 'View details' })
  await details.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('heading', { level: 1, name: 'Work details' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
})
