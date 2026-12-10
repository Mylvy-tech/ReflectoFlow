import {buildQuoteRequest} from '../../../../shared/data/quote-request.data'
import {deleteQuoteRequests, findQuoteRequests} from '../../../../shared/utils/database'
import {expect, test} from '../../fixtures/base-pages'


const emailsToClean: string[] = []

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

  // The confirmation is shown, and the focus is on it (it must be visible on a phone too)
  await expect(quoteRequestPage.confirmationTitle).toBeVisible({timeout: 15_000})
  await expect(quoteRequestPage.confirmationTitle).toBeInViewport()
  await expect(quoteRequestPage.confirmationTitle).toBeFocused()
  await expect(quoteRequestPage.reference).not.toBeEmpty()

  // Exactly one row, with the status SUBMITTED and the cleaned values
  const saved = await findQuoteRequests(data.email)
  expect(saved).toHaveLength(1)
  expect(saved[0]).toMatchObject({
    status: 'SUBMITTED',
    phone: '5145551234',
    postal_code: 'J3L 1A1',
    project_type: 'RESIDENTIAL',
    requested_window_count: 6,
  })

  // The reference shown to the visitor is the public id of the saved request
  await expect(quoteRequestPage.reference).toHaveText(saved[0]!.quote_request_id)
})

test('an empty form shows the messages and sends nothing to the API', async ({
                                                                               page,
                                                                               quoteRequestPage,
                                                                             }) => {
  let apiCalls = 0
  await page.route('**/api/quote-requests', async (route) => {
    apiCalls += 1
    await route.continue()
  })

  await quoteRequestPage.goto()
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('name')).toBeVisible()
  await expect(quoteRequestPage.errorFor('email')).toBeVisible()
  await expect(quoteRequestPage.errorFor('requestedWindowCount')).toBeVisible()
  await expect(quoteRequestPage.field('name')).toBeFocused()
  expect(apiCalls).toBe(0)
})


test('invalid email shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  let apiCalls = 0
  await page.route('**/api/quote-requests', async (route) => {
    apiCalls += 1
    await route.continue()
  })

  const data = buildQuoteRequest()
  data.email = 'not-an-email'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('email')).toBeVisible()
  await expect(quoteRequestPage.field('email')).toBeFocused()
  expect(apiCalls).toBe(0)
})

test('invalid phone shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  let apiCalls = 0
  await page.route('**/api/quote-requests', async (route) => {
    apiCalls += 1
    await route.continue()
  })

  const data = buildQuoteRequest()
  data.phone = '123' // too short

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('phone')).toBeVisible()
  await expect(quoteRequestPage.field('phone')).toBeFocused()
  expect(apiCalls).toBe(0)
})

test('invalid postal code shows an error and does not call the API', async ({
  page,
  quoteRequestPage,
}) => {
  let apiCalls = 0
  await page.route('**/api/quote-requests', async (route) => {
    apiCalls += 1
    await route.continue()
  })

  const data = buildQuoteRequest()
  data.postalCode = '12345'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('postalCode')).toBeVisible()
  await expect(quoteRequestPage.field('postalCode')).toBeFocused()
  expect(apiCalls).toBe(0)
})

test('window count must be at least 1', async ({ page, quoteRequestPage }) => {
  let apiCalls = 0
  await page.route('**/api/quote-requests', async (route) => {
    apiCalls += 1
    await route.continue()
  })

  const data = buildQuoteRequest()
  data.windowCount = '0'

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.errorFor('requestedWindowCount')).toBeVisible()
  await expect(quoteRequestPage.field('requestedWindowCount')).toBeFocused()
  expect(apiCalls).toBe(0)
})

test('successful submission works in English', async ({
  page,
  quoteRequestPage,
}) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()

  // Switch to English
  await page.getByTestId('language-en').click()

  await quoteRequestPage.fillIn(data)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.confirmationTitle).toBeVisible({ timeout: 15_000 })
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

  await expect(quoteRequestPage.confirmationTitle).toBeVisible({ timeout: 15_000 })

  // Click "New request"
  await quoteRequestPage.page.locator('[data-test="new-request"]').click()

  // Form is back and empty
  await expect(quoteRequestPage.field('name')).toBeVisible()
  await expect(quoteRequestPage.field('name')).toHaveValue('')
  await expect(quoteRequestPage.field('email')).toHaveValue('')
  await expect(quoteRequestPage.confirmationTitle).toBeHidden()
})