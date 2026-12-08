import { test, expect, type Page } from '@playwright/test'
import { clerk, setupClerkTestingToken } from '@clerk/testing/playwright'

type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

const API_BASE_URL =
  process.env.VITE_API_BASE_URL || 'http://localhost:8080'

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
})

async function getToken(page: Page, role: Role): Promise<string> {
  const email = process.env[`E2E_${role}_EMAIL`]?.trim()

  if (!email) {
    throw new Error(`Missing E2E email for ${role}`)
  }

  await page.goto('/quote-request')

  await clerk.loaded({ page })

  await clerk.signIn({
    page,
    emailAddress: email,
  })

  await page.waitForFunction(
    () => Boolean((window as any).Clerk?.session),
    undefined,
    { timeout: 15000 }
  )

  const token = await page.evaluate(async () => {
    return await (window as any).Clerk.session.getToken()
  })

  if (!token) {
    throw new Error(`Failed to retrieve token for ${role}`)
  }

  return token
}

test.describe('Account API Authentication', () => {

  test('Visitor cannot retrieve authenticated account', async ({ request }) => {
    const response = await request.get(
      `${API_BASE_URL}/api/auth/me`
    )

    expect(response.status()).toBe(401)
  })

  test('Invalid token is rejected', async ({ request }) => {
    const response = await request.get(
      `${API_BASE_URL}/api/auth/me`,
      {
        headers: {
          Authorization: 'Bearer invalid-token',
        },
      }
    )

    expect(response.status()).toBe(401)
  })

  const roles: Role[] = [
    'OWNER',
    'CLIENT',
    'SUBCONTRACTOR',
  ]

  for (const role of roles) {
    test(`${role} retrieves correct account`, async ({ page, request }) => {
      const token = await getToken(page, role)

      const response = await request.get(
        `${API_BASE_URL}/api/auth/me`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
          },
        }
      )

      expect(response.status()).toBe(200)

      const account = await response.json()

      expect(account.userId).toBeTruthy()
      expect(account.role).toBe(role)
    })
  }
})