import { randomBytes } from 'node:crypto'
import { testClient } from '../../../../shared/data/accountDetails'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertTrackingLink } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  insertActiveSubcontractor,
  scheduleSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { completeSiteEvaluation, findQuoteDecision, insertQuote } from '../../../../shared/utils/tracking-database'
import { expect, test } from '../../fixtures/client-pages'

// US-18 (RFS-19): a signed-in Client approves the quote they received

const DAY = 24 * 60 * 60 * 1000
const quoteRequestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), subcontractorEmails.splice(0))
})

// A request sent from this email (or from a stranger's), with a finished site evaluation,
// a sent quote and a tracking link
async function sentQuote(email?: string) {
  const request = buildSubmittedQuoteRequest('approve-quote', new Date())
  if (email) request.email = email
  quoteRequestEmails.push(request.email)
  const requestId = await insertQuoteRequest(request)

  const subcontractorEmail = `approve-${randomBytes(6).toString('hex')}@example.com`
  subcontractorEmails.push(subcontractorEmail)
  const subcontractorId = await insertActiveSubcontractor('Camille Martin', subcontractorEmail)
  const startsAt = new Date(Date.now() - DAY)
  const evaluationId = await scheduleSiteEvaluation(requestId, subcontractorId, startsAt,
    new Date(startsAt.getTime() + 2 * 60 * 60 * 1000))
  await completeSiteEvaluation(evaluationId)
  const quoteId = await insertQuote(evaluationId, 'SENT')

  const token = randomBytes(32).toString('base64url')
  await insertTrackingLink(requestId, token, new Date(Date.now() + DAY))
  return { quoteId, token }
}

// AC 1 and AC 2, from the tracking link to the installation job.
// Fails if approving does not save the answer, does not create the job, or hides the next step.
test('a Client approves their quote from the tracking page', async ({ page, trackingPage, clientQuotePage }, testInfo) => {
  const { quoteId, token } = await sentQuote(testClient.emailFor(testInfo.project.name))

  await trackingPage.goto(token)
  await page.getByRole('link', { name: 'Se connecter pour approuver la soumission' }).click()

  await expect(clientQuotePage.status).toHaveText('En attente de votre réponse')
  await expect(clientQuotePage.total).toContainText('402,41')
  await clientQuotePage.approve.click()

  await expect(clientQuotePage.status).toHaveText('Acceptée')
  await expect(clientQuotePage.nextStep).toHaveText('Prochaine étape : choisir une date pour votre installation.')

  const decision = await findQuoteDecision(quoteId)
  expect(decision.status).toBe('ACCEPTED')
  expect(decision.responded_at).not.toBeNull()
  expect(decision.jobs).toBe(1)

  // The answer is saved: it is still there after opening the pages again, with nothing left to approve
  await clientQuotePage.goto(quoteId)
  await expect(clientQuotePage.status).toHaveText('Acceptée')
  await expect(clientQuotePage.approve).toHaveCount(0)
  await trackingPage.goto(token)
  await expect(page.locator('[data-test="tracking-quote-accepted"]')).toBeVisible()
})

// AC 6. Fails if a signed-in Client can see the amounts of someone else's quote.
test('a Client cannot see the quote of another Client', async ({ page, clientQuotePage }) => {
  const { quoteId } = await sentQuote() // sent from an email that is not on this account

  await clientQuotePage.goto(quoteId)

  await expect(clientQuotePage.denied).toBeVisible()
  await expect(clientQuotePage.approve).toHaveCount(0)
  await expect(page.getByText('402,41')).toHaveCount(0)
  expect((await findQuoteDecision(quoteId)).status).toBe('SENT')
})
