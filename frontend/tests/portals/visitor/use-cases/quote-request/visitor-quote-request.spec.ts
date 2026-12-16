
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

test('a visitor submits the form and exactly one SUBMITTED request is saved', async ({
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

test('a visitor can select an address suggestion with arrow keys and submit it', async ({
  page,
  quoteRequestPage,
}) => {
  const data = buildQuoteRequest()
  emailsToClean.push(data.email)
  const formattedAddress = '456 Rue du Test, Montréal, QC H2X 1Y4'

  await page.route('**/api/addresses/autocomplete**', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify([
        {
          street: '456 Rue du Test',
          city: 'Montréal',
          province: 'QC',
          postalCode: 'H2X 1Y4',
          formatted: formattedAddress,
        },
        {
          street: '700 Avenue Demo',
          city: 'Montréal',
          province: 'QC',
          postalCode: 'H3A 2K6',
          formatted: '700 Avenue Demo, Montréal, QC H3A 2K6',
        },
        {
          street: 'Unformatted address',
          city: null,
          province: null,
          postalCode: null,
          formatted: null,
        },
      ]),
    })
  })

  await quoteRequestPage.goto()
  const autocompleteRequest = page.waitForRequest((candidate) =>
    candidate.url().includes('/api/addresses/autocomplete'),
  )
  await quoteRequestPage.field('street').fill('456 Rue du')
  const request = await autocompleteRequest

  const requestUrl = new URL(request.url())
  expect(requestUrl.searchParams.get('text')).toBe('456 Rue du')
  expect(requestUrl.searchParams.get('lang')).toBe('fr')

  const addressSuggestions = page.getByRole('listbox')
  const suggestion = addressSuggestions.getByRole('option', {
    name: formattedAddress,
    exact: true,
  })
  await expect(suggestion).toBeVisible()
  await expect(addressSuggestions.getByRole('option')).toHaveCount(2)
  const geoapifyAttribution = page.locator(
    '.address-attribution a[href="https://www.geoapify.com/"]',
  )
  const openStreetMapAttribution = page.locator(
    '.address-attribution a[href="https://www.openstreetmap.org/copyright"]',
  )
  await expect(geoapifyAttribution).toBeVisible()
  await expect(geoapifyAttribution).toHaveText('Propulsé par Geoapify')
  await expect(openStreetMapAttribution).toBeVisible()
  await expect(openStreetMapAttribution).toHaveText('© Les contributeurs d’OpenStreetMap')

  const streetField = quoteRequestPage.field('street')
  await streetField.press('ArrowDown')
  await expect(streetField).toHaveAttribute(
    'aria-activedescendant',
    'address-suggestion-0',
  )
  await streetField.press('ArrowDown')
  await expect(streetField).toHaveAttribute(
    'aria-activedescendant',
    'address-suggestion-1',
  )
  await streetField.press('ArrowUp')
  await expect(streetField).toHaveAttribute(
    'aria-activedescendant',
    'address-suggestion-0',
  )
  await streetField.press('Enter')

  await expect(quoteRequestPage.field('street')).toHaveValue('456 Rue du Test')
  await expect(quoteRequestPage.field('city')).toHaveValue('Montréal')
  await expect(quoteRequestPage.field('province')).toHaveValue('QC')
  await expect(quoteRequestPage.field('postalCode')).toHaveValue('H2X 1Y4')

  await quoteRequestPage.field('name').fill(data.name)
  await quoteRequestPage.field('email').fill(data.email)
  await quoteRequestPage.field('phone').fill(data.phone)
  await quoteRequestPage.field('projectType').selectOption(data.projectType)
  await quoteRequestPage.field('requestedWindowCount').fill(data.windowCount)
  await quoteRequestPage.submit()

  await expect(quoteRequestPage.confirmationTitle).toBeVisible({
    timeout: 15_000,
  })

  const saved = await findQuoteRequests(data.email)
  expect(saved).toHaveLength(1)
  expect(saved[0]).toMatchObject({
    street: '456 Rue du Test',
    city: 'Montréal',
    province: 'QC',
    postal_code: 'H2X 1Y4',
    status: 'SUBMITTED',
  })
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
