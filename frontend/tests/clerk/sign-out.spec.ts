import { test, expect, type Page } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'
import { getCredentials, signIn, type Role } from './clerk-sign-in'

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
  await page.goto('/sign-in')
})

async function signInAs(page: Page, role: Role) {
  const { email, password } = getCredentials(role)
  await signIn(page, email, password)
}

async function expectSignedOutAtHome(page: Page) {
  await expect(page).toHaveURL(/\/$/, { timeout: 15000 })
  await expect.poll(() => page.evaluate(() => Boolean(window.Clerk?.session))).toBe(false)
}

async function signOutFromSiteHeader(page: Page) {
  const menu = page.locator('button[aria-controls="site-navigation-panel"]')
  if (await menu.isVisible()) await menu.click()
  await page.getByRole('button', { name: /^(Déconnexion|Sign out)$/ }).click()
}

const workspaces: { role: Role, path: string }[] = [
  { role: 'OWNER', path: '/owner' },
  { role: 'SUBCONTRACTOR', path: '/subcontractor/work' },
]

for (const workspace of workspaces) {
  test(`${workspace.role} signs out, returns home and must sign in again`, async ({ page }) => {
    await signInAs(page, workspace.role)
    await expect(page).toHaveURL(new RegExp(`${workspace.path}$`), { timeout: 15000 })

    await page.getByRole('button', { name: /^(Déconnexion|Sign out)$/ }).click()
    await expectSignedOutAtHome(page)

    await page.goto(workspace.path)
    await expect(page).toHaveURL(/\/sign-in/, { timeout: 15000 })
  })
}

test('CLIENT signs out, returns home and must sign in again', async ({ page }) => {
  await signInAs(page, 'CLIENT')
  await expect(page).toHaveURL(/\/client$/, { timeout: 15000 })

  await signOutFromSiteHeader(page)
  await expectSignedOutAtHome(page)

  await page.goto('/start')
  await expect(page).toHaveURL(/\/sign-in/, { timeout: 15000 })
})
