
import type { Page } from '@playwright/test'

import { buildQuoteRequest } from '../../../../shared/data/quote-request.data'
import {
  deleteQuoteRequests,
  findQuoteRequests,
} from '../../../../shared/utils/database'
import { expect, test } from '../../fixtures/base-pages'

const emailsToClean: string[] = []

async function countQuoteRequestCalls(page: Page) {
  let apiCalls = 0

  await page.route('**/api/quote-requests', async (route) => {
    apiCalls++
    await route.continue()
  })

  return () => apiCalls
}

test.afterEach(async () => {
  await deleteQuoteRequests(emailsToClean.splice(0))
})

test('a guest submits the form and exactly one SUBMITTED request is saved', async ({
  quoteRequestPage,
}) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  // The confirmation is shown, and the focus is on it
  await expect(quoteRequestPage.confirmationTitle).toBeVisible({
    timeout: 15_000,
  })
  await expect(quoteRequestPage.confirmationTitle).toBeInViewport()
  await expect(quoteRequestPage.confirmationTitle).toBeFocused()
  await expect(quoteRequestPage.reference).not.toBeEmpty()

  // Exactly one row, with the expected status and cleaned values
  const saved = await findQuoteRequests(data.email)

  expect(saved).toHaveLength(1)
  expect(saved[0]).toMatchObject({
    status: 'SUBMITTED',
    phone: '5145551234',
    postal_code: 'J3L 1A1',
    project_type: 'RESIDENTIAL',
    requested_window_count: 6,
  })

  // The displayed reference matches the saved public ID
  await expect(quoteRequestPage.reference).toHaveText(
    saved[0]!.quote_request_id,
  )
})

test('an empty form shows the messages and sends nothing to the API', async ({
  page,
  quoteRequestPage,
}) => {
  const getApiCalls = await countQuoteRequestCalls(page)

  await quoteRequestPage.goto()
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('name')).toBeVisible()
  await expect(quoteRequestPage.errorFor('email')).toBeVisible()
  await expect(
    quoteRequestPage.errorFor('requestedWindowCount'),
  ).toBeVisible()

  await expect(quoteRequestPage.field('name')).toBeFocused()

  expect(getApiCalls()).toBe(0)
})

test('invalid email shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  const getApiCalls = await countQuoteRequestCalls(page)

  const data = buildQuoteRequest()
  data.email = 'not-an-email'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('email')).toBeVisible()
  await expect(quoteRequestPage.field('email')).toBeFocused()

  expect(getApiCalls()).toBe(0)
})

test('invalid phone shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  const getApiCalls = await countQuoteRequestCalls(page)

  const data = buildQuoteRequest()
  data.phone = '123'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('phone')).toBeVisible()
  await expect(quoteRequestPage.field('phone')).toBeFocused()

  expect(getApiCalls()).toBe(0)
})

test('invalid postal code shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  const getApiCalls = await countQuoteRequestCalls(page)

  const data = buildQuoteRequest()
  data.postalCode = '12345'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('postalCode')).toBeVisible()
  await expect(quoteRequestPage.field('postalCode')).toBeFocused()

  expect(getApiCalls()).toBe(0)
})

test('window count must be at least 1', async ({
  page,
  quoteRequestPage,
}) => {
  const getApiCalls = await countQuoteRequestCalls(page)

  const data = buildQuoteRequest()
  data.windowCount = '0'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(
    quoteRequestPage.errorFor('requestedWindowCount'),
  ).toBeVisible()

  await expect(
    quoteRequestPage.field('requestedWindowCount'),
  ).toBeFocused()

  expect(getApiCalls()).toBe(0)
})

test('successful submission works in English', async ({
  page,
  quoteRequestPage,
}) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()

  // Switch to English
  const englishButton = page.locator('[data-test="language-en"]')

  await expect(englishButton).toBeVisible()
  await englishButton.click()

  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.confirmationTitle).toBeVisible({
    timeout: 15_000,
  })

  // Verify that the application actually switched to English
  await expect(page.locator('html')).toHaveAttribute('lang', 'en')
  await expect(quoteRequestPage.confirmationTitle).toHaveText(
    'Thank you, your request was sent',
  )

  await expect(quoteRequestPage.confirmationTitle).toBeFocused()
  await expect(quoteRequestPage.reference).not.toBeEmpty()

  const saved = await findQuoteRequests(data.email)

  expect(saved).toHaveLength(1)
  expect(saved[0]).toMatchObject({
    status: 'SUBMITTED',
    project_type: 'RESIDENTIAL',
  })
})

test('after success, New request button resets the form', async ({
  quoteRequestPage,
}) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.confirmationTitle).toBeVisible({
    timeout: 15_000,
  })

  // Click New request
  await quoteRequestPage.startNewRequest()

  // Form is back and empty
  await expect(quoteRequestPage.field('name')).toBeVisible()
  await expect(quoteRequestPage.field('name')).toHaveValue('')
  await expect(quoteRequestPage.field('email')).toHaveValue('')
  await expect(quoteRequestPage.confirmationTitle).toBeHidden()
})
