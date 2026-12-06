import { randomUUID } from 'node:crypto'
import { testSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildQuoteRequest } from '../../../../shared/data/quote-request.data'
import { subcontractorFormLabels, subcontractorSubmitShadow } from '../../../../shared/data/uiConstants'
import {
  deleteQuoteRequests,
  deleteSubcontractor,
  findQuoteRequests,
  findSubcontractors,
  insertInactiveSubcontractor,
  preventSubcontractorDeletion,
} from '../../../../shared/utils/database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'
import { test as guestTest } from '../../fixtures/base-pages'
import { postSubcontractor } from '../../fixtures/subcontractor-api'

const { fr, en } = subcontractorFormLabels

function formContact(email: string) {
  return { fullName: testSubcontractor.fullName, email, phone: testSubcontractor.formattedPhone }
}

test('an Owner opens a blank Add Subcontractor form from the dashboard', async ({ dashboardPage, addSubcontractorPage }) => {
  await dashboardPage.goto()
  const reviewRequests = dashboardPage.reviewRequests
  await expect(reviewRequests).toBeDisabled()
  await expect(reviewRequests).toHaveAccessibleDescription('Indisponible')
  await expect(reviewRequests).toHaveCSS('background-color', 'rgb(47, 51, 55)')
  await expect(reviewRequests).toHaveCSS('height', '43px')
  await dashboardPage.addSubcontractorLink.click({ timeout: 5_000 })

  await expect(addSubcontractorPage.heading()).toBeVisible()
  await expect(addSubcontractorPage.field('fullName')).toBeEmpty()
  await expect(addSubcontractorPage.field('email')).toBeEmpty()
  await expect(addSubcontractorPage.field('phone')).toBeEmpty()
})

test('the Owner can open, navigate and validate the form with the keyboard', async ({ page, dashboardPage, addSubcontractorPage }) => {
  await dashboardPage.goto()

  await dashboardPage.addSubcontractorLink.focus()
  await page.keyboard.press('Enter')
  await expect(addSubcontractorPage.heading()).toBeFocused()

  for (const field of ['fullName', 'email', 'phone'] as const) {
    await page.keyboard.press('Tab')
    await expect(addSubcontractorPage.field(field)).toBeFocused()
  }

  await page.keyboard.press('Tab')
  await expect(addSubcontractorPage.submitButton()).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(addSubcontractorPage.field('fullName')).toBeFocused()
})

test('the Owner can correct each field error in either language', async ({ page, addSubcontractorPage }) => {
  await addSubcontractorPage.goto()
  await addSubcontractorPage.field('email').fill('camille@')
  await addSubcontractorPage.field('phone').fill('514 55')
  await addSubcontractorPage.submit()

  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(page.getByText('Entrez une adresse courriel valide.')).toBeVisible()
  await expect(addSubcontractorPage.field('fullName')).toBeFocused()
  await expect(addSubcontractorPage.field('phone')).toHaveAttribute('aria-invalid', 'true')

  const languageSwitch = page.getByRole('button', { name: fr.switchLanguage })
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr')
  await expect(languageSwitch).not.toHaveAttribute('lang')
  await expect(languageSwitch.getByText('EN', { exact: true })).toHaveAttribute('lang', 'en')
  await languageSwitch.click()
  await expect(page.getByText('Enter a valid email address.')).toBeVisible()
  await expect(addSubcontractorPage.field('email', 'en')).toHaveValue('camille@')
  const footer = page.getByRole('contentinfo')
  await expect(footer.getByRole('heading', { name: 'Contact', exact: true })).toBeVisible()
  await expect(footer.getByRole('link', { name: 'Reflecto Prestige' })).toHaveCSS('font-weight', '600')
})

test('the Owner saves an active Subcontractor and sees the invitation confirmation', async ({
  page, addSubcontractorPage, subcontractorRecordPage,
}) => {
  const email = `camille.${randomUUID()}@example.com`
  await addSubcontractorPage.goto()
  await page.getByRole('button', { name: fr.switchLanguage }).click()

  try {
    await addSubcontractorPage.fillIn(formContact(email), 'en')
    const created = await addSubcontractorPage.submitAndWaitForResponse('en')
    expect(created.status()).toBe(201)
    const { id } = await created.json() as { id: number }
    await subcontractorRecordPage.waitForRecord(id)

    const heading = subcontractorRecordPage.heading('en')
    await expect(heading).toBeVisible()
    await expect(heading).toBeFocused()
    await expect(subcontractorRecordPage.invitationStatus('invitationSent', 'en')).toBeVisible()
    await expect(page.getByText(email)).toBeVisible()
    const saved = await findSubcontractors(email)
    expect(saved).toEqual([
      {
        id,
        email,
        full_name: testSubcontractor.fullName,
        phone: testSubcontractor.phone,
        active: true,
        clerk_user_id: null,
        clerk_invitation_id: `inv_${id}`,
        invitation_status: 'SENT',
      },
    ])
  } finally {
    await deleteSubcontractor(email)
  }
})

guestTest('a signed-out visitor cannot open the Add Subcontractor form', async ({ page, addSubcontractorPage }) => {
  await addSubcontractorPage.goto()
  await expect(page).toHaveURL('/quote-request')
  await expect(addSubcontractorPage.heading()).toBeHidden()
})

test('the Owner sees that the Subcontractor was added when email delivery fails', async ({
  addSubcontractorPage, subcontractorRecordPage,
}) => {
  const email = `camille.${randomUUID()}@delivery-fails.example.com`
  await addSubcontractorPage.goto()

  try {
    await addSubcontractorPage.fillIn(formContact(email))
    await addSubcontractorPage.submit()

    await expect(subcontractorRecordPage.heading()).toBeVisible()
    await expect(subcontractorRecordPage.invitationStatus('invitationNeedsRetry')).toBeVisible()
    await expect(subcontractorRecordPage.invitationStatus('invitationSent')).toBeHidden()
    const saved = await findSubcontractors(email)
    expect(saved).toMatchObject([{ active: true, invitation_status: 'FAILED' }])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('the Owner keeps their entries and can correct a duplicate email', async ({
  page, addSubcontractorPage, subcontractorRecordPage,
}, testInfo) => {
  const duplicate = `camille.${randomUUID()}@pending-invitation.example.com`
  const replacement = `camille.${randomUUID()}@example.com`
  await addSubcontractorPage.goto()

  try {
    await addSubcontractorPage.fillIn(formContact(duplicate))
    const conflict = await addSubcontractorPage.submitAndWaitForResponse()
    expect(conflict.status()).toBe(409)

    const emailField = addSubcontractorPage.field('email')
    await expect(emailField).toHaveAttribute('aria-invalid', 'true')
    await expect(emailField).toHaveAccessibleDescription(fr.duplicateEmail)
    await expect(emailField).toHaveCSS('border-top-color', 'rgb(158, 48, 52)')
    await expect(emailField).toHaveCSS('color', 'rgb(81, 97, 109)')
    await expect(addSubcontractorPage.submitButton()).toHaveCSS('box-shadow', subcontractorSubmitShadow[testInfo.project.name])
    await expect(page.getByText(fr.duplicateEmail)).toBeVisible()
    await expect(emailField).toBeFocused()
    expect(await findSubcontractors(duplicate)).toEqual([])

    await page.getByRole('button', { name: fr.switchLanguage }).click()
    await expect(addSubcontractorPage.field('email', 'en')).toHaveAccessibleDescription(en.duplicateEmail)
    await expect(page.getByText(en.duplicateEmail)).toBeVisible()
    await expect(addSubcontractorPage.field('email', 'en')).toHaveValue(duplicate)
    await expect(addSubcontractorPage.field('fullName', 'en')).toHaveValue(testSubcontractor.fullName)
    await expect(addSubcontractorPage.field('phone', 'en')).toHaveValue(testSubcontractor.formattedPhone)
    await addSubcontractorPage.field('email', 'en').fill(replacement)
    await addSubcontractorPage.submit('en')

    await expect(subcontractorRecordPage.heading('en')).toBeFocused()
    await expect(subcontractorRecordPage.invitationStatus('invitationSent', 'en')).toBeVisible()
    expect(await findSubcontractors(replacement)).toMatchObject([{ active: true, invitation_status: 'SENT' }])
  } finally {
    await deleteSubcontractor(duplicate)
    await deleteSubcontractor(replacement)
  }
})

test('the form shows its fallback when a conflict has an unrecognized field error', async ({ page, addSubcontractorPage }) => {
  await addSubcontractorPage.goto()
  await page.route('**/api/subcontractors', (route) => {
    if (route.request().method() !== 'POST') return route.continue()
    return route.fulfill({
      status: 409,
      headers: { 'access-control-allow-origin': new URL(page.url()).origin },
      json: { errors: [{ field: 'email', message: 'Conflict', code: 'unknown.code' }] },
    })
  })

  await addSubcontractorPage.fillIn(formContact('unrecognized-error@example.com'))
  await addSubcontractorPage.submit()

  await expect(page.getByRole('alert')).toHaveText(
    'L’ajout n’a pas pu être confirmé. Vérifiez les coordonnées avant de réessayer.',
  )
  await expect(addSubcontractorPage.field('email')).toHaveValue('unrecognized-error@example.com')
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
