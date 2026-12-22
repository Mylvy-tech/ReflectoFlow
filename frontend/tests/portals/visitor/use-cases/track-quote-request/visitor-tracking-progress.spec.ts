import { randomBytes } from 'node:crypto'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertTrackingLink } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  insertActiveSubcontractor,
  scheduleSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { completeSiteEvaluation, insertQuote } from '../../../../shared/utils/tracking-database'
import { expect, test } from '../../fixtures/base-pages'

// UC-02 / US-28: the tracking page follows the request until the quote is sent

const DAY = 24 * 60 * 60 * 1000
const quoteRequestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), subcontractorEmails.splice(0))
})

// A request with a scheduled site evaluation, and a working tracking link to it
async function scheduledRequest(label: string) {
  const request = buildSubmittedQuoteRequest(label, new Date())
  quoteRequestEmails.push(request.email)
  const requestId = await insertQuoteRequest(request)

  const subcontractorEmail = `${label}-${Date.now()}@example.com`
  subcontractorEmails.push(subcontractorEmail)
  const subcontractorId = await insertActiveSubcontractor('Camille Martin', subcontractorEmail)
  const startsAt = new Date(Date.now() + 7 * DAY)
  const evaluationId = await scheduleSiteEvaluation(requestId, subcontractorId, startsAt,
    new Date(startsAt.getTime() + 2 * 60 * 60 * 1000))

  const token = randomBytes(32).toString('base64url')
  await insertTrackingLink(requestId, token, new Date(Date.now() + DAY))
  return { evaluationId, token }
}

test('the tracking page shows the scheduled site evaluation', async ({ page, trackingPage }) => {
  const { token } = await scheduledRequest('tracking-scheduled')

  await trackingPage.goto(token)

  // AC 1 and AC 2
  await expect(page.locator('[aria-current="step"]')).toContainText('Évaluation planifiée')
  await expect(page.locator('[data-test="tracking-appointment"]')).toBeVisible()
  await expect(page.locator('[data-test="tracking-quote"]')).toHaveCount(0)
})

test('a quote being prepared shows no amounts', async ({ page, trackingPage }) => {
  const { evaluationId, token } = await scheduledRequest('tracking-draft')
  await completeSiteEvaluation(evaluationId)
  await insertQuote(evaluationId, 'DRAFT')

  await trackingPage.goto(token)

  // AC 4
  await expect(page.locator('[data-test="tracking-quote-preparing"]')).toBeVisible()
  await expect(page.locator('[data-test="tracking-quote"]')).toHaveCount(0)
  await expect(page.getByText('402,41')).toHaveCount(0)
})

test('a sent quote shows its lines, taxes and total', async ({ page, trackingPage }) => {
  const { evaluationId, token } = await scheduledRequest('tracking-sent')
  await completeSiteEvaluation(evaluationId)
  const quoteId = await insertQuote(evaluationId, 'SENT')

  await trackingPage.goto(token)

  // AC 3
  await expect(page.locator('[aria-current="step"]')).toContainText('Soumission envoyée')
  await expect(page.locator('[data-test="tracking-quote-line"]')).toHaveCount(1)
  await expect(page.locator('[data-test="tracking-quote-gst"]')).toContainText('17,50')
  await expect(page.locator('[data-test="tracking-quote-qst"]')).toContainText('34,91')
  await expect(page.locator('[data-test="tracking-quote-total"]')).toContainText('402,41')
  await expect(page.locator('[data-test="tracking-quote-expires"]')).toContainText('Valide jusqu’au')

  // US-18: the sent quote is approved from the Client's account
  const approveLink = page.getByRole('link', { name: 'Se connecter pour approuver la soumission' })
  await expect(approveLink).toHaveAttribute('href', `/client/quotes/${quoteId}`)
})
