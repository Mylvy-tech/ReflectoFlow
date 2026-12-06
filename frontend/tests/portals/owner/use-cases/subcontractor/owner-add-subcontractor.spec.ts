import { randomUUID } from 'node:crypto'
import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import { testSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildQuoteRequest } from '../../../../shared/data/quote-request.data'
import { ownerPaths, subcontractorFormLabels } from '../../../../shared/data/uiConstants'
import {
  deleteQuoteRequests,
  deleteSubcontractor,
  findQuoteRequests,
  findSubcontractors,
  insertInactiveSubcontractor,
  preventSubcontractorDeletion,
} from '../../../../shared/utils/database'

const { fr, en } = subcontractorFormLabels

function signInAsOwner(page: Page) {
  return page.addInitScript(({ key, role }) => sessionStorage.setItem(key, role), {
    key: testCredentials.roleKey,
    role: testCredentials.ownerRole,
  })
}

function postSubcontractor(request: APIRequestContext, email: string) {
  return request.post(process.env.REFLECTOFLOW_TEST_API_URL + '/api/subcontractors', {
    headers: { Authorization: 'Bearer ' + testCredentials.ownerToken, 'Accept-Language': 'en' },
    data: { fullName: testSubcontractor.fullName, email, phone: testSubcontractor.phone },
  })
}

test('an Owner opens a blank Add Subcontractor form from the dashboard', async ({ page }) => {
  await signInAsOwner(page)
  await page.goto(ownerPaths.dashboard)
  const reviewRequests = page.getByRole('button', { name: 'Examiner les demandes' })
  await expect(reviewRequests).toBeDisabled()
  await expect(reviewRequests).toHaveAccessibleDescription('Indisponible')
  await expect(reviewRequests).toHaveCSS('background-color', 'rgb(47, 51, 55)')
  await expect(reviewRequests).toHaveCSS('height', '43px')
  await page.getByRole('link', { name: fr.heading }).click({ timeout: 5_000 })

  await expect(page.getByRole('heading', { name: fr.heading })).toBeVisible()
  await expect(page.getByLabel(fr.fullName)).toBeEmpty()
  await expect(page.getByLabel(fr.email)).toBeEmpty()
  await expect(page.getByLabel(fr.phone)).toBeEmpty()
})

test('the Owner can open, navigate and validate the form with the keyboard', async ({ page }) => {
  await signInAsOwner(page)
  await page.goto(ownerPaths.dashboard)

  await page.getByRole('link', { name: fr.heading }).focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('heading', { name: fr.heading })).toBeFocused()

  for (const field of [fr.fullName, fr.email, fr.phone]) {
    await page.keyboard.press('Tab')
    await expect(page.getByLabel(field)).toBeFocused()
  }

  await page.keyboard.press('Tab')
  await expect(page.getByRole('button', { name: fr.submit })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(page.getByLabel(fr.fullName)).toBeFocused()
})

test('the Owner can correct each field error in either language', async ({ page }) => {
  await signInAsOwner(page)
  await page.goto(ownerPaths.addSubcontractor)
  await page.getByLabel(fr.email).fill('camille@')
  await page.getByLabel(fr.phone).fill('514 55')
  await page.getByRole('button', { name: fr.submit }).click()

  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(page.getByText('Entrez une adresse courriel valide.')).toBeVisible()
  await expect(page.getByLabel(fr.fullName)).toBeFocused()
  await expect(page.getByLabel(fr.phone)).toHaveAttribute('aria-invalid', 'true')

  const languageSwitch = page.getByRole('button', { name: fr.switchLanguage })
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr')
  await expect(languageSwitch).not.toHaveAttribute('lang')
  await expect(languageSwitch.getByText('EN', { exact: true })).toHaveAttribute('lang', 'en')
  await languageSwitch.click()
  await expect(page.getByText('Enter a valid email address.')).toBeVisible()
  await expect(page.getByLabel(en.email)).toHaveValue('camille@')
  const footer = page.getByRole('contentinfo')
  await expect(footer.getByRole('heading', { name: 'Contact', exact: true })).toBeVisible()
  await expect(footer.getByRole('link', { name: 'Reflecto Prestige' })).toHaveCSS('font-weight', '600')
})

test('the Owner saves an active Subcontractor and sees the invitation confirmation', async ({ page }) => {
  const email = `camille.${randomUUID()}@example.com`
  await signInAsOwner(page)
  await page.goto(ownerPaths.addSubcontractor)
  await page.getByRole('button', { name: fr.switchLanguage }).click()

  try {
    await page.getByLabel(en.fullName).fill(testSubcontractor.fullName)
    await page.getByLabel(en.email).fill(email)
    await page.getByLabel(en.phone).fill(testSubcontractor.formattedPhone)
    const [created] = await Promise.all([
      page.waitForResponse(
        (response) =>
          response.request().method() === 'POST' && response.url().endsWith('/api/subcontractors'),
      ),
      page.getByRole('button', { name: en.submit }).click(),
    ])
    expect(created.status()).toBe(201)

    const heading = page.getByRole('heading', { name: en.added })
    await expect(heading).toBeVisible()
    await expect(heading).toBeFocused()
    await expect(page.getByText(en.invitationSent, { exact: true })).toBeVisible()
    await expect(page.getByText(email)).toBeVisible()
    const saved = await findSubcontractors(email)
    expect(saved).toEqual([
      {
        email,
        full_name: testSubcontractor.fullName,
        phone: testSubcontractor.phone,
        active: true,
        clerk_user_id: null,
        invitation_status: 'SENT',
      },
    ])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('a signed-out visitor cannot open the Add Subcontractor form', async ({ page }) => {
  await page.goto(ownerPaths.addSubcontractor)
  await expect(page).toHaveURL('/quote-request')
  await expect(page.getByRole('heading', { name: fr.heading })).toBeHidden()
})

test('the Owner sees that the Subcontractor was added when email delivery fails', async ({ page }) => {
  const email = `camille.${randomUUID()}@delivery-fails.example.com`
  await signInAsOwner(page)
  await page.goto(ownerPaths.addSubcontractor)

  try {
    await page.getByLabel(fr.fullName).fill(testSubcontractor.fullName)
    await page.getByLabel(fr.email).fill(email)
    await page.getByLabel(fr.phone).fill(testSubcontractor.formattedPhone)
    await page.getByRole('button', { name: fr.submit }).click()

    await expect(page.getByRole('heading', { name: fr.added })).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Invitation à réessayer' })).toBeVisible()
    await expect(page.getByRole('heading', { name: fr.invitationSent })).toBeHidden()
    const saved = await findSubcontractors(email)
    expect(saved).toMatchObject([{ active: true, invitation_status: 'FAILED' }])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('the Owner keeps their entries and can correct a duplicate email', async ({ page }, testInfo) => {
  const duplicate = `camille.${randomUUID()}@pending-invitation.example.com`
  const replacement = `camille.${randomUUID()}@example.com`
  if (testInfo.project.name === 'chromium') await page.setViewportSize({ width: 1440, height: 1000 })
  await signInAsOwner(page)
  await page.goto(ownerPaths.addSubcontractor)

  try {
    await page.getByLabel(fr.fullName).fill(testSubcontractor.fullName)
    await page.getByLabel(fr.email).fill(duplicate)
    await page.getByLabel(fr.phone).fill(testSubcontractor.formattedPhone)
    const [conflict] = await Promise.all([
      page.waitForResponse((response) =>
        response.request().method() === 'POST' && response.url().endsWith('/api/subcontractors'),
      ),
      page.getByRole('button', { name: fr.submit }).click(),
    ])
    expect(conflict.status()).toBe(409)

    await expect(page.getByLabel(fr.email)).toHaveAttribute('aria-invalid', 'true')
    await expect(page.getByLabel(fr.email)).toHaveAccessibleDescription(fr.duplicateEmail)
    await expect(page.getByLabel(fr.email)).toHaveCSS('border-top-color', 'rgb(158, 48, 52)')
    await expect(page.getByLabel(fr.email)).toHaveCSS('color', 'rgb(81, 97, 109)')
    if (testInfo.project.name === 'chromium') {
      await expect(page.getByRole('button', { name: fr.submit })).toHaveCSS('box-shadow', 'none')
    }
    await expect(page.getByText(fr.duplicateEmail)).toBeVisible()
    await expect(page.getByLabel(fr.email)).toBeFocused()
    expect(await findSubcontractors(duplicate)).toEqual([])

    await page.getByRole('button', { name: fr.switchLanguage }).click()
    await expect(page.getByLabel(en.email)).toHaveAccessibleDescription(en.duplicateEmail)
    await expect(page.getByText(en.duplicateEmail)).toBeVisible()
    await expect(page.getByLabel(en.email)).toHaveValue(duplicate)
    await expect(page.getByLabel(en.fullName)).toHaveValue(testSubcontractor.fullName)
    await expect(page.getByLabel(en.phone)).toHaveValue(testSubcontractor.formattedPhone)
    await page.getByLabel(en.email).fill(replacement)
    await page.getByRole('button', { name: en.submit }).click()

    await expect(page.getByRole('heading', { name: en.added })).toBeFocused()
    await expect(page.getByText(en.invitationSent, { exact: true })).toBeVisible()
    expect(await findSubcontractors(replacement)).toMatchObject([{ active: true, invitation_status: 'SENT' }])
  } finally {
    await deleteSubcontractor(duplicate)
    await deleteSubcontractor(replacement)
  }
})

test('the form shows its fallback when a conflict has an unrecognized field error', async ({ page }) => {
  await signInAsOwner(page)
  await page.goto(ownerPaths.addSubcontractor)
  await page.route('**/api/subcontractors', (route) => {
    if (route.request().method() !== 'POST') return route.continue()
    return route.fulfill({
      status: 409,
      headers: { 'access-control-allow-origin': new URL(page.url()).origin },
      json: { errors: [{ field: 'email', message: 'Conflict', code: 'unknown.code' }] },
    })
  })

  await page.getByLabel(fr.fullName).fill(testSubcontractor.fullName)
  await page.getByLabel(fr.email).fill('unrecognized-error@example.com')
  await page.getByLabel(fr.phone).fill(testSubcontractor.formattedPhone)
  await page.getByRole('button', { name: fr.submit }).click()

  await expect(page.getByRole('alert')).toHaveText(
    'L’ajout n’a pas pu être confirmé. Vérifiez les coordonnées avant de réessayer.',
  )
  await expect(page.getByLabel(fr.email)).toHaveValue('unrecognized-error@example.com')
})

test('two simultaneous requests with the same normalized email create one Subcontractor', async ({ request }) => {
  const email = `camille.${randomUUID()}@example.com`

  try {
    const responses = await Promise.all([
      postSubcontractor(request, ` ${email.toUpperCase()} `),
      postSubcontractor(request, email),
    ])
    expect(responses.map((response) => response.status()).sort()).toEqual([201, 409])
    const conflict = responses.find((response) => response.status() === 409)
    expect(await conflict?.json()).toMatchObject({
      errors: [{ field: 'email', code: 'subcontractor.email.duplicate', message: en.duplicateEmail }],
    })
    expect(await findSubcontractors(email)).toMatchObject([{ email, invitation_status: 'SENT' }])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('PostgreSQL and the API reject a variant of an inactive roster email', async ({ request }) => {
  const email = `camille.${randomUUID()}@example.com`
  const emailVariant = `\u00a0\t${email.toUpperCase()} \ufeff`

  try {
    await insertInactiveSubcontractor(email)
    await expect(insertInactiveSubcontractor(emailVariant)).rejects.toMatchObject({ code: '23514' })
    await expect(insertInactiveSubcontractor(email)).rejects.toMatchObject({ code: '23505' })

    const response = await postSubcontractor(request, emailVariant)
    expect(response.status()).toBe(409)
    expect(await findSubcontractors(email)).toMatchObject([{ email, active: false }])
  } finally {
    await deleteSubcontractor(emailVariant)
    await deleteSubcontractor(email)
  }
})

for (const domain of ['clerk-account.example.com', 'pending-invitation.example.com']) {
  test(`the API refuses an email already in Clerk (${domain})`, async ({ request }) => {
    const email = `camille.${randomUUID()}@${domain}`

    try {
      const response = await postSubcontractor(request, email)
      expect(response.status()).toBe(409)
      expect(await response.json()).toMatchObject({
        errors: [{ field: 'email', code: 'subcontractor.email.duplicate', message: en.duplicateEmail }],
      })
      expect(await findSubcontractors(email)).toEqual([])
    } finally {
      await deleteSubcontractor(email)
    }
  })
}

test('a late Clerk conflict leaves no roster record even when a delete is unavailable', async ({ request }) => {
  const email = `camille.${randomUUID()}@invited-during-save.example.com`
  const allowDeletion = await preventSubcontractorDeletion(email)

  try {
    const response = await postSubcontractor(request, email)
    expect(response.status()).toBe(409)
    expect(await findSubcontractors(email)).toEqual([])
  } finally {
    await allowDeletion()
    await deleteSubcontractor(email)
  }
})

test('an email used for a guest quote request can still receive an invitation', async ({ request }) => {
  const { windowCount, ...quote } = buildQuoteRequest()

  try {
    const response = await request.post(process.env.REFLECTOFLOW_TEST_API_URL + '/api/quote-requests', {
      data: { ...quote, phone: quote.phone.replaceAll('-', ''), requestedWindowCount: Number(windowCount) },
    })
    expect(response.status(), await response.text()).toBe(201)
    expect(await findQuoteRequests(quote.email)).toMatchObject([{ status: 'SUBMITTED' }])

    const created = await postSubcontractor(request, quote.email)
    expect(created.status()).toBe(201)
    expect(await findSubcontractors(quote.email)).toMatchObject([{ active: true, invitation_status: 'SENT' }])
  } finally {
    await deleteSubcontractor(quote.email)
    await deleteQuoteRequests([quote.email])
  }
})

test('the API checks the Owner role and rejects invalid fields before saving', async ({ request }) => {
  const endpoint = process.env.REFLECTOFLOW_TEST_API_URL + '/api/subcontractors'
  const email = 'a'.repeat(65) + '@' + randomUUID() + '.example.com'
  const data = { fullName: ' ', email, phone: '514 55' }

  const signedOut = await request.post(endpoint, { data })
  expect(signedOut.status()).toBe(401)

  const subcontractor = await request.post(endpoint, {
    headers: { Authorization: 'Bearer ' + testCredentials.subcontractorToken },
    data,
  })
  expect(subcontractor.status()).toBe(403)

  const owner = await request.post(endpoint, {
    headers: { Authorization: 'Bearer ' + testCredentials.ownerToken, 'Accept-Language': 'en' },
    data,
  })
  expect(owner.status()).toBe(400)
  expect(await owner.json()).toMatchObject({
    errors: expect.arrayContaining([
      { field: 'fullName', code: 'subcontractor.fullName.required', message: 'Enter the full name.' },
      { field: 'email', code: 'subcontractor.email.invalid', message: 'Enter a valid email address.' },
      { field: 'phone', code: 'subcontractor.phone.invalid', message: 'Enter a 10-digit phone number.' },
    ]),
  })
  expect(await findSubcontractors(email)).toEqual([])
})
