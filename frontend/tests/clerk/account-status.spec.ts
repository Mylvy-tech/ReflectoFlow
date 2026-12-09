import { test, expect, type Page } from '@playwright/test'
import { setupClerkTestingToken } from '@clerk/testing/playwright'

const ACCOUNT_ENDPOINT = /\/api\/auth\/me(?:\?.*)?$/
const VERIFICATION_CODE = '424242'

test.describe.configure({ mode: 'serial' })

test.beforeEach(async ({ page }) => {
  page.on('console', (message) => {
    console.log(`[Browser] ${message.type()}: ${message.text()}`)
  })

  page.on('pageerror', (error) => {
    console.log('[Browser error]', error.message)
  })

  page.on('request', (request) => {
    if (request.url().includes('/api/')) {
      console.log('[Request]', request.method(), request.url())
    }
  })

  page.on('response', (response) => {
    if (response.url().includes('/api/')) {
      console.log('[Response]', response.status(), response.url())
    }
  })

  page.on('requestfailed', (request) => {
    console.log(
      '[Request failed]',
      request.url(),
      request.failure()?.errorText,
    )
  })

  await setupClerkTestingToken({ page })
  await page.goto('/sign-in')
})

async function clickContinue(page: Page) {
  await page.getByRole('button', {
    name: /^(continue|continuer)$/i,
  }).click()
}

async function enterVerificationCode(page: Page) {
  const otpInputs = page.locator(
    'input[data-input-otp], input[autocomplete="one-time-code"]',
  )

  await expect(otpInputs.first()).toBeVisible()

  await otpInputs.first().pressSequentially(VERIFICATION_CODE)
}

async function enterPassword(
  page: Page,
  email: string,
  password: string,
) {
  await page.locator('input[name="identifier"]').fill(email)

  await clickContinue(page)

  const passwordInput = page.locator('input[name="password"]')

  const alternativeMethod = page
    .getByRole('button', {
      name: /try another way|essayer une autre méthode/i,
    })
    .or(
      page.getByRole('link', {
        name: /try another way|essayer une autre méthode/i,
      }),
    )

  await expect(
    passwordInput.or(alternativeMethod).first(),
  ).toBeVisible({
    timeout: 15000,
  })

  if (!(await passwordInput.isVisible())) {
    await alternativeMethod.click()

    await page.getByText(
      /^(use password|password|utiliser le mot de passe|mot de passe)$/i,
    ).click()
  }

  await passwordInput.fill(password)

  await clickContinue(page)
}

async function signInAsClient(page: Page) {
  const email = process.env.E2E_CLIENT_EMAIL?.trim()
  const password = process.env.E2E_CLIENT_PASSWORD

  if (!email || !password) {
    throw new Error('Missing CLIENT credentials')
  }

  await enterPassword(page, email, password)

  const otpInput = page.locator(
    'input[data-input-otp], input[autocomplete="one-time-code"]',
  ).first()

  const sessionEstablished = page.waitForFunction(
    () => Boolean((window as any).Clerk?.session),
    undefined,
    { timeout: 15000 },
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
    { timeout: 15000 },
  )
}

test('displays loading message while fetching account', async ({ page }) => {
  let releaseRequest!: () => void
  let requestIntercepted = false

  const pendingRequest = new Promise<void>((resolve) => {
    releaseRequest = resolve
  })

  await page.route(ACCOUNT_ENDPOINT, async (route) => {
    console.log('Account request intercepted')

    requestIntercepted = true

    await pendingRequest
    await route.continue()
  })

  const loading = page.locator('[data-test="account-loading"]')
  const error = page.locator('[data-test="account-error"]')

  try {
    await signInAsClient(page)

    await expect.poll(() => requestIntercepted, {
      message: 'Expected the account API request to be intercepted',
      timeout: 15000,
    }).toBe(true)

    await expect(loading).toBeVisible()

    await expect(error).not.toBeVisible()
  } finally {
    releaseRequest()
  }

  await expect(loading).not.toBeVisible()

  await expect(page).toHaveURL(/\/quote-request$/, {
    timeout: 15000,
  })

  await expect(page.locator('main')).toBeVisible()

  await expect(error).not.toBeVisible()
})

test('displays account error when backend fails', async ({ page }) => {
  let requestIntercepted = false

  await page.route(ACCOUNT_ENDPOINT, async (route) => {
    console.log('Simulating HTTP 500')

    requestIntercepted = true

    await route.fulfill({
      status: 500,
      contentType: 'application/json',
      body: JSON.stringify({
        message: 'Internal server error',
      }),
    })
  })

  await signInAsClient(page)

  await expect.poll(() => requestIntercepted, {
    message: 'Expected the HTTP 500 simulation to be triggered',
    timeout: 15000,
  }).toBe(true)

  await expect(
    page.locator('[data-test="account-error"]'),
  ).toBeVisible()

  await expect(
    page.locator('[data-test="account-loading"]'),
  ).not.toBeVisible()
})

test('displays account error when backend is unreachable', async ({ page }) => {
  let requestIntercepted = false

  await page.route(ACCOUNT_ENDPOINT, async (route) => {
    console.log('Simulating connection refused')

    requestIntercepted = true

    await route.abort('connectionrefused')
  })

  await signInAsClient(page)

  await expect.poll(() => requestIntercepted, {
    message: 'Expected the connection failure simulation to be triggered',
    timeout: 15000,
  }).toBe(true)

  await expect(
    page.locator('[data-test="account-error"]'),
  ).toBeVisible()

  await expect(
    page.locator('[data-test="account-loading"]'),
  ).not.toBeVisible()
})