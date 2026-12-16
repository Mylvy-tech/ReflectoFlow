import { expect, type Page } from '@playwright/test'

export type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

const VERIFICATION_CODE = '424242'

export function getCredentials(role: Role) {
  const email = process.env[`E2E_${role}_EMAIL`]?.trim()
  const password = process.env[`E2E_${role}_PASSWORD`]

  if (!email || !password) {
    throw new Error(`Missing credentials for ${role}`)
  }

  return { email, password }
}

export async function clickContinue(page: Page) {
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

export async function enterPassword(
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

export async function signIn(
  page: Page,
  email: string,
  password: string
) {
  await enterPassword(page, email, password)

  const otpInput = page.locator(
    'input[data-input-otp], input[autocomplete="one-time-code"]'
  ).first()

  const sessionEstablished = page.waitForFunction(
    () => Boolean(window.Clerk?.session),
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
    () => Boolean(window.Clerk?.session),
    undefined,
    { timeout: 15000 }
  )
}
