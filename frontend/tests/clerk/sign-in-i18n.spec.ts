import { test, expect } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
  await page.goto('/sign-in')
})

// US-63: the site header has one FR/EN toggle; the page starts in French
test('sign-in form switches between French and English', async ({ page }) => {
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr')
  await expect(
    page.getByRole('button', { name: /^continuer$/i })
  ).toBeVisible()

  await page.locator('[data-test="language-en"]').click()
  await expect(page.locator('html')).toHaveAttribute('lang', 'en')
  await expect(
    page.getByRole('button', { name: /^continue$/i })
  ).toBeVisible()

  await page.locator('[data-test="language-fr"]').click()
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr')
  await expect(
    page.getByRole('button', { name: /^continuer$/i })
  ).toBeVisible()
})