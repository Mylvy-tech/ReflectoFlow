import { test, expect, type Page } from '@playwright/test'
import { clerk, setupClerkTestingToken } from '@clerk/testing/playwright'

type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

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
      const clerk = (window as any).Clerk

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