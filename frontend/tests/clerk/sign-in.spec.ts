import { test, expect } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'
import { clickContinue, enterPassword, getCredentials, signIn } from './clerk-sign-in'

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
  await page.goto('/sign-in')
})

test.describe('Sign In Interface', () => {

  test('Sign-in page displays correctly', async ({ page }) => {
    await expect(page).toHaveURL(/\/sign-in/)

    await expect(
      page.locator('input[name="identifier"]')
    ).toBeVisible()
  })

  test('CLIENT can sign in with valid credentials', async ({ page }) => {
    const { email, password } = getCredentials('CLIENT')

    await signIn(page, email, password)

    await expect(page).toHaveURL(/\/quote-request$/, {
      timeout: 15000,
    })

    await expect(page.locator('main')).toBeVisible()
  })

  test('OWNER can sign in and open the Owner workspace', async ({ page }) => {
    const { email, password } = getCredentials('OWNER')

    await signIn(page, email, password)

    await expect(page).toHaveURL(/\/owner$/, {
      timeout: 15000,
    })

    await expect(page.locator('a[href="/owner/subcontractors/new"]')).toBeVisible()
  })

  test('SUBCONTRACTOR can sign in and open My work', async ({ page }) => {
    const { email, password } = getCredentials('SUBCONTRACTOR')

    await signIn(page, email, password)

    await expect(page).toHaveURL(/\/subcontractor\/work$/, {
      timeout: 15000,
    })

    await expect(page.locator('h1')).toHaveText(/Mon travail|My work/)
  })

  test('Incorrect password is rejected', async ({ page }) => {
    const { email } = getCredentials('CLIENT')

    await enterPassword(page, email, 'IncorrectPassword123!')

    await expect(
      page.locator('.cl-formFieldErrorText').first()
    ).toBeVisible()

    await expect(page).toHaveURL(/\/sign-in/)

    const hasSession = await page.evaluate(() => {
      return Boolean(window.Clerk?.session)
    })

    expect(hasSession).toBe(false)
  })

  test('Nonexistent account is rejected', async ({ page }) => {
    await page.locator('input[name="identifier"]').fill(
      'nonexistent-account+clerk_test@example.com'
    )

    await clickContinue(page)

    await expect(
      page.locator('.cl-formFieldErrorText').first()
    ).toBeVisible()

    await expect(page).toHaveURL(/\/sign-in/)

    const hasSession = await page.evaluate(() => {
      return Boolean(window.Clerk?.session)
    })

    expect(hasSession).toBe(false)
  })
})
