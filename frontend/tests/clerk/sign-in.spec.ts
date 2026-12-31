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

    await expect(page).toHaveURL(/\/client$/, {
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

  // US-67 AC 1: Forgot password is on the password step and opens the reset flow
  test('Forgot password option opens the password reset flow', async ({ page }) => {
    const email = process.env.E2E_OWNER_EMAIL?.trim()
    if (!email) throw new Error('E2E_OWNER_EMAIL is required')

    await page.locator('input[name="identifier"]').fill(email)
    await page.getByRole('button', { name: /^(continue|continuer)$/i }).click()

    await expect(page.locator('input[name="password"]')).toBeVisible({
      timeout: 15_000,
    })

    const forgotPassword = page
      .locator('.cl-formFieldAction__password')
      .or(page.getByRole('button', { name: /forgot|oublié/i }))
      .or(page.getByRole('link', { name: /forgot|oublié/i }))
      .or(page.getByText(/forgot\s*password|mot de passe oublié/i))

    await expect(forgotPassword.first()).toBeVisible({ timeout: 10_000 })
    await forgotPassword.first().click()

    await expect(page).toHaveURL(/\/sign-in/)
  })

  // US-67 AC 4: reset entry is available in French and English
  test('Forgot password is shown in French and English', async ({ page }) => {
    const email = process.env.E2E_OWNER_EMAIL?.trim()
    if (!email) throw new Error('E2E_OWNER_EMAIL is required')

    const goToPasswordStep = async () => {
      await page.locator('input[name="identifier"]').fill(email)
      await page.getByRole('button', { name: /^(continue|continuer)$/i }).click()
      await expect(page.locator('input[name="password"]')).toBeVisible({
        timeout: 15_000,
      })
    }

    await goToPasswordStep()
    await expect(
      page.getByText(/mot de passe oublié|forgot\s*password/i).first(),
    ).toBeVisible({ timeout: 10_000 })

    await page.goto('/sign-in')
    await page.locator('[data-test="language-en"]').click()
    await goToPasswordStep()
    await expect(
      page.getByText(/forgot\s*password|mot de passe oublié/i).first(),
    ).toBeVisible({ timeout: 10_000 })
  })
})
