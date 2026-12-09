import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { deleteQuoteRequests } from '../../../../shared/utils/database'
import { insertQuoteRequest, setQuoteRequestStatus } from '../../../../shared/utils/quote-request-database'
import { test as guestTest } from '@playwright/test'
import { NewQuoteRequestsPage } from '../../page-objects/pages/new-quote-requests.page'
import { expect, test } from '../../fixtures/new-quote-requests-pages'

const ONE_HOUR_MS = 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000

const emailsToClean: string[] = []

test.afterEach(async () => {
  await deleteQuoteRequests(emailsToClean.splice(0))
})

test('the owner sees the new requests, newest first, with the client, address, project type and date', async ({
  newQuoteRequestsPage,
}) => {
  const older = buildSubmittedQuoteRequest('older', new Date(Date.now() - ONE_HOUR_MS))
  const newer = buildSubmittedQuoteRequest('newer', new Date())
  emailsToClean.push(older.email, newer.email)
  await insertQuoteRequest(older)
  await insertQuoteRequest(newer)

  await newQuoteRequestsPage.open()

  const newerRow = newQuoteRequestsPage.rowFor(newer.name)
  await expect(newerRow).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(newerRow).toContainText(`${newer.street}, ${newer.city}, ${newer.province} ${newer.postalCode}`)
  await expect(newerRow).toContainText('Résidentiel')
  const shownDate = await newQuoteRequestsPage.dateOf(newerRow).getAttribute('datetime')
  expect(new Date(shownDate ?? '').getTime()).toBe(newer.requestedAt.getTime())

  const names = await newQuoteRequestsPage.rows.locator('h3').allTextContents()
  expect(names.indexOf(newer.name)).toBeGreaterThanOrEqual(0)
  expect(names.indexOf(newer.name)).toBeLessThan(names.indexOf(older.name))
})

test('a request that is no longer SUBMITTED leaves the list when the owner refreshes', async ({
  newQuoteRequestsPage,
}) => {
  const request = buildSubmittedQuoteRequest('assigned', new Date())
  emailsToClean.push(request.email)
  const quoteRequestId = await insertQuoteRequest(request)

  await newQuoteRequestsPage.open()
  await expect(newQuoteRequestsPage.rowFor(request.name)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })

  await setQuoteRequestStatus(quoteRequestId, 'UNDER_REVIEW')
  await newQuoteRequestsPage.open()

  await expect(newQuoteRequestsPage.rows.first().or(newQuoteRequestsPage.emptyNotice)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(newQuoteRequestsPage.rowFor(request.name)).toHaveCount(0)
})

test('with no new request, the owner sees a message saying so', async ({ page, newQuoteRequestsPage }) => {
  await page.route('**/api/owner/quote-requests/new', (route) => route.fulfill({ json: [] }))

  await newQuoteRequestsPage.open()

  await expect(newQuoteRequestsPage.emptyNotice).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(newQuoteRequestsPage.rows).toHaveCount(0)
})

test('the dashboard button opens the new requests inside the Owner workspace', async ({ page }) => {
  await page.goto('/owner')

  await page.getByRole('link', { name: 'Examiner les demandes' }).click()

  await expect(page).toHaveURL('/owner/quote-requests')
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Demandes reçues')
  await expect(page.getByRole('navigation', { name: 'Navigation propriétaire' })).toBeVisible()
})

guestTest('a signed-out visitor cannot see the new requests', async ({ page }) => {
  const newQuoteRequestsPage = new NewQuoteRequestsPage(page)
  await newQuoteRequestsPage.open()

  await expect(page).toHaveURL('/quote-request', { timeout: LOAD_TIMEOUT_MS })
  await expect(newQuoteRequestsPage.rows).toHaveCount(0)
})
