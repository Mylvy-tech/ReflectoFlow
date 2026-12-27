import { randomBytes } from 'node:crypto'
import { test, expect } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'
import { clickContinue, getCredentials } from './clerk-sign-in'

// US-11 (RFS-27), AC 2, with the real Clerk sign-up box.
// Fails if someone whose email already has an account is not asked to sign in, or has no link to do it.
// No account is created: Clerk refuses the email.
test('an email that already has an account is asked to sign in instead', async ({ page }) => {
  await setupClerkTestingToken({ page })
  await page.goto('/sign-up')

  await page.locator('input[name="emailAddress"]').fill(getCredentials('CLIENT').email)
  await page.locator('input[name="password"]').fill(randomBytes(18).toString('base64url'))
  await clickContinue(page)

  await expect(page.getByText(/Un compte existe déjà avec ce courriel/).first()).toBeVisible({ timeout: 15000 })

  await page.getByRole('link', { name: 'Se connecter' }).click()
  await expect(page).toHaveURL(/\/sign-in/)
  await expect(page.locator('input[name="identifier"]')).toBeVisible()
})
