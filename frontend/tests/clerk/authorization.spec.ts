import { test, expect, type Page } from '@playwright/test'
import { clerk, setupClerkTestingToken } from '@clerk/testing/playwright'

type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'
type ClerkWindow = Window & {
  Clerk?: {
    session?: unknown
    user?: unknown
  }
}

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
})

async function signIn(page: Page, role: Role) {
  const email = process.env[`E2E_${role}_EMAIL`]?.trim()

  if (!email) {
    throw new Error(`Missing E2E email for ${role}`)
  }

  console.log('Signing in as:', role)

  await page.goto('/quote-request')

  await clerk.loaded({ page })

  await clerk.signIn({
    page,
    emailAddress: email,
  })

  // Verify that Clerk has established a session
  await page.waitForFunction(
    () => {
      const clerk = (window as ClerkWindow).Clerk

      return Boolean(clerk?.session && clerk?.user)
    },
    undefined,
    { timeout: 15000 }
  )

  console.log('Clerk session established for:', role)
}

test.describe('Quote Request Authorization', () => {

  test('Visitor can access quote request', async ({ page }) => {
    await page.goto('/quote-request')

    await expect(page).toHaveURL(/\/quote-request$/)
    await expect(page.locator('main')).toBeVisible()
  })

  test('CLIENT can access quote request', async ({ page }) => {
    await signIn(page, 'CLIENT')

    await page.goto('/quote-request')

    await expect(page).toHaveURL(/\/quote-request$/)
    await expect(page.locator('main')).toBeVisible()
  })

  test('authenticated CLIENT can submit a quote request', async ({ page }) => {
    await signIn(page, 'CLIENT')

    await page.route('**/api/quote-requests', async (route) => {
      await route.fulfill({
        status: 201,
        contentType: 'application/json',
        body: JSON.stringify({
          quoteRequestId: 'authenticated-client-request',
          status: 'SUBMITTED',
          requestedAt: '2026-12-12T00:00:00Z',
        }),
      })
    })

    await page.goto('/quote-request')
    await expect(page.locator('main')).toBeVisible()
    await page.waitForFunction(() =>
      Boolean((window as ClerkWindow).Clerk?.session),
    )
    await page.locator('#field-name').fill('Authenticated Client')
    await page.locator('#field-email').fill('authenticated-client@example.com')
    await page.locator('#field-phone').fill('5145551234')
    await page.locator('#field-street').fill('123 Main Street')
    await page.locator('#field-city').fill('Montreal')
    await page.locator('#field-province').selectOption('QC')
    await page.locator('#field-postalCode').fill('H2X 1Y4')
    await page.locator('#field-projectType').selectOption('RESIDENTIAL')
    await page.locator('#field-requestedWindowCount').fill('6')
    const submission = page.waitForRequest(
      (request) =>
        request.url().includes('/api/quote-requests') &&
        request.method() === 'POST',
    )
    await page.locator('[data-test="submit"]').click()

    const submittedRequest = await submission
    expect(submittedRequest.method()).toBe('POST')
    expect(submittedRequest.postDataJSON()).toMatchObject({
      name: 'Authenticated Client',
      email: 'authenticated-client@example.com',
      street: '123 Main Street',
    })
    await expect(page.locator('[data-test="reference"]')).toHaveText(
      'authenticated-client-request',
    )
  })

  test('OWNER cannot access quote request', async ({ page }) => {
    await signIn(page, 'OWNER')

    await page.goto('/quote-request')

    await expect(page).toHaveURL(/\/forbidden$/, {
      timeout: 15000,
    })

    await expect(page.locator('h1')).toHaveText('403')
  })

  test('SUBCONTRACTOR cannot access quote request', async ({ page }) => {
    await signIn(page, 'SUBCONTRACTOR')

    await page.goto('/quote-request')

    await expect(page).toHaveURL(/\/forbidden$/, {
      timeout: 15000,
    })

    await expect(page.locator('h1')).toHaveText('403')
  })

})