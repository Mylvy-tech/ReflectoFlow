import { test, expect, type Page } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'

type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

const VERIFICATION_CODE = '424242'

test.beforeEach(async ({ page }) => {
  await setupClerkTestingToken({ page })
  await page.goto('/sign-in')
})

function getCredentials(role: Role) {
  const email = process.env[`E2E_${role}_EMAIL`]?.trim()
  const password = process.env[`E2E_${role}_PASSWORD`]

  if (!email || !password) {
    throw new Error(`Missing credentials for ${role}`)
  }

  return { email, password }
}

async function clickContinue(page: Page) {
  await page.getByRole('button', {
    name: /^(continue|continuer)$/i,
  }).click()
}

async function enterVerificationCode(page: Page) {
  const otpInputs = page.locator(
    'input[data-input-otp], input[autocomplete="one-time-code"]'
  )

  await expect(otpInputs.first()).toBeVisible()

  await otpInputs.first().pressSequentially(VERIFICATION_CODE)
}

async function enterPassword(
  page: Page,
  email: string,
  password: string
) {
  await page.locator('input[name="identifier"]').fill(email)

  await clickContinue(page)

  const passwordInput = page.locator('input[name="password"]')

  const alternativeMethod = page.getByRole('button', {
    name: /try another way/i,
  }).or(
    page.getByRole('link', {
      name: /try another way/i,
    })
  )

  await expect(
    passwordInput.or(alternativeMethod).first()
  ).toBeVisible({ timeout: 15000 })

  if (!(await passwordInput.isVisible())) {
    await alternativeMethod.click()

    await page.getByText(/^(use password|password)$/i).click()
  }

  await passwordInput.fill(password)

  await clickContinue(page)
}

async function signIn(
  page: Page,
  email: string,
  password: string
) {
  await enterPassword(page, email, password)

  const otpInput = page.locator(
    'input[data-input-otp], input[autocomplete="one-time-code"]'
  ).first()

  const sessionEstablished = page.waitForFunction(
    () => Boolean((window as any).Clerk?.session),
    undefined,
    { timeout: 15000 }
  )

  const verificationRequired = otpInput.waitFor({
    state: 'visible',
    timeout: 15000,
  })

  const nextStep = await Promise.race([
    sessionEstablished.then(() => 'session'),
    verificationRequired.then(() => 'verification'),
  ])

  if (nextStep === 'verification') {
    await enterVerificationCode(page)
  }

  await page.waitForFunction(
    () => Boolean((window as any).Clerk?.session),
    undefined,
    { timeout: 15000 }
  )
}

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
      return Boolean((window as any).Clerk?.session)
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
      return Boolean((window as any).Clerk?.session)
    })

    expect(hasSession).toBe(false)
  })
})
