import { randomBytes } from 'node:crypto'
import { buildQuoteRequest } from '../../../../shared/data/quote-request.data'
import {
  countTrackingLinks,
  deleteQuoteRequests,
  findQuoteRequests,
  hashToken,
  insertTrackingLink,
} from '../../../../shared/utils/database'
import { expect, test } from '../../fixtures/base-pages'
import type { QuoteRequestPage } from '../../page-objects/pages/quote-request.page'

// UC-02 / US-27: a guest follows a quote request with the secure link from the email.

const emailsToClean: string[] = []

test.afterEach(async () => {
  // Deleting the requests also deletes their tracking links (ON DELETE CASCADE)
  await deleteQuoteRequests(emailsToClean.splice(0))
})

const DAY = 24 * 60 * 60 * 1000

// Sends the form like a guest, and returns the public id of the saved request
async function submitAQuoteRequest(quoteRequestPage: QuoteRequestPage): Promise<string> {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()
  await expect(quoteRequestPage.confirmationTitle).toBeVisible({ timeout: 15_000 })

  const saved = await findQuoteRequests(data.email)
  expect(saved).toHaveLength(1)
  return saved[0]!.quote_request_id
}

// A token like the app's: 32 random bytes in Base64 URL-safe text
function newToken(): string {
  return randomBytes(32).toString('base64url')
}

// If this fails, the helper does not hash like the app, and the other tests prove nothing.
// Same official SHA-256 vector as TrackingTokenServiceTest.hash_isSha256InLowercaseHex (back end).
test('the test helper hashes tokens exactly like the app', () => {
  expect(hashToken('abc')).toBe('ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad')
})

test('a guest submits a request, gets a tracking link, and the link shows the request', async ({
  page,
  quoteRequestPage,
  trackingPage,
}) => {
  const requestId = await submitAQuoteRequest(quoteRequestPage)

  // AC 1: the guest is told about the email, and the app saved exactly one link for the request
  await expect(page.locator('[data-test="tracking-email-notice"]')).toBeVisible()
  expect(await countTrackingLinks(requestId)).toBe(1)

  // The app's token is only stored as a hash, so the test adds a link with a token it knows
  const token = newToken()
  await insertTrackingLink(requestId, token, new Date(Date.now() + 90 * DAY))

  // AC 2: the link shows this request and its status
  await trackingPage.goto(token)
  await expect(trackingPage.reference).toHaveText(requestId)
  await expect(trackingPage.status).toBeVisible()
  await expect(page.getByText('@example.com')).toHaveCount(0) // no personal data on the page
})

test('an expired link shows the expired page with the company contact', async ({
  quoteRequestPage,
  trackingPage,
}) => {
  const requestId = await submitAQuoteRequest(quoteRequestPage)
  const token = newToken()
  await insertTrackingLink(requestId, token, new Date(Date.now() - DAY))

  await trackingPage.goto(token)

  // AC 3
  await expect(trackingPage.expired).toBeVisible()
  await expect(trackingPage.contact).toBeVisible()
  await expect(trackingPage.reference).toHaveCount(0)
})

test('an unknown link shows the invalid-link page with the company contact', async ({ trackingPage }) => {
  await trackingPage.goto(newToken())

  // AC 4
  await expect(trackingPage.invalid).toBeVisible()
  await expect(trackingPage.contact).toBeVisible()
})
