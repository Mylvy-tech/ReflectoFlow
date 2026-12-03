import {buildQuoteRequest} from '../../../../shared/data/quote-request.data'
import {deleteQuoteRequests, findQuoteRequests} from '../../../../shared/utils/database'
import {expect, test} from '../../fixtures/base-pages'


const emailsToClean: string[] = []

test.afterEach(async () => {
  await deleteQuoteRequests(emailsToClean.splice(0))
})

test('a guest submits the form and exactly one SUBMITTED request is saved', async ({
                                                                                     quoteRequestPage,
                                                                                     page,
                                                                                   }) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(data)
  page.on('response', async (response) => {
    if (response.url().includes('/api/quote-requests')) {
      console.log('API STATUS:', response.status())
      console.log('API BODY:', await response.text())
    }
  })
  page.on('pageerror', (error) => {
    console.log('PAGE ERROR:', error.message)
  })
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
