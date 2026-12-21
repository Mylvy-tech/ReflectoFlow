import { randomUUID } from 'node:crypto'
import { testSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildQuoteRequest } from '../../../../shared/data/quote-request.data'
import {
  subcontractorFormLabels,
  subcontractorSubmitShadow,
} from '../../../../shared/data/uiConstants'
import {
  deleteQuoteRequests,
  deleteSubcontractor,
  findQuoteRequests,
  findSubcontractors,
  insertInactiveSubcontractor,
  preventSubcontractorDeletion,
  rejectSubcontractorAtCommit,
} from '../../../../shared/utils/database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'
import { test as guestTest } from '../../fixtures/base-pages'
import { postSubcontractor } from '../../fixtures/subcontractor-api'

const { fr, en } = subcontractorFormLabels

test('the Owner gets feedback and can retry when sign-out fails', async ({
  page, dashboardPage,
}) => {
  test.slow() // A cold Vite server loads both the Owner and visitor routes in this test.
  await dashboardPage.goto()
  await page.evaluate((key) => sessionStorage.setItem(key, 'true'), testCredentials.failSignOutKey)

  await page.getByRole('button', { name: 'Déconnexion' }).click()
  const feedback = page.getByRole('alert')
  await expect(feedback).toHaveText('La déconnexion a échoué. Réessayez.')
  await expect(page).toHaveURL('/owner')

  await page.getByRole('button', { name: fr.switchLanguage }).click()
  await expect(feedback).toHaveText('Could not sign out. Try again.')
  await page.getByRole('button', { name: 'Sign out' }).click()
  await page.waitForURL('/')
})

function formContact(email: string) {
  return { fullName: testSubcontractor.fullName, email, phone: testSubcontractor.formattedPhone }
}

test('the Owner can open, navigate and validate the form with the keyboard', async ({
  page, browserName, dashboardPage, addSubcontractorPage,
}) => {
  await dashboardPage.goto()
  await expect(dashboardPage.addSubcontractorLink).toBeVisible()

  const skipLink = page.getByRole('link', { name: 'Aller au contenu principal' })
  if (browserName === 'chromium') {
    await page.keyboard.press('Tab')
    await expect(skipLink).toBeFocused()

    const header = page.getByRole('banner')
    await page.keyboard.press('Tab')
    await expect(header.getByRole('link', { name: 'Reflecto Prestige' })).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(header.getByRole('button', { name: fr.switchLanguage })).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(header.getByRole('link', { name: /^(Accueil|Tableau de bord)$/ })).toBeFocused()
  }

  await skipLink.focus()
  await expect(skipLink).toBeFocused()
  await expect(skipLink).toBeInViewport()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('main')).toBeFocused()

  // WebKit's keyboard settings can skip links in the sequential focus order.
  if (browserName === 'webkit') await dashboardPage.addSubcontractorLink.focus()
  else {
    await page.keyboard.press('Tab')
    await expect(dashboardPage.reviewRequestsLink).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(page.getByRole('link', { name: 'Voir les projets' })).toBeFocused()
    await page.keyboard.press('Tab')
  }
  await expect(dashboardPage.addSubcontractorLink).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(addSubcontractorPage.heading()).toBeFocused()

  for (const field of ['fullName', 'email', 'phone'] as const) {
    const input = addSubcontractorPage.field(field)
    await page.keyboard.press('Tab')
    await expect(input).toBeFocused()
    await expect(input).toBeEmpty()
  }

  await page.keyboard.press('Tab')
  await expect(addSubcontractorPage.submitButton()).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(addSubcontractorPage.field('fullName')).toBeFocused()
})

test('the Owner can correct each field error in either language', async ({
  page, addSubcontractorPage,
}) => {
  await addSubcontractorPage.goto()
  await addSubcontractorPage.field('email').fill('camille@')
  await addSubcontractorPage.field('phone').fill('514 55')
  await addSubcontractorPage.submit()

  await expect(page.getByText('Entrez le nom complet.')).toBeVisible()
  await expect(page.getByText('Entrez une adresse courriel valide.')).toBeVisible()
  await expect(addSubcontractorPage.field('fullName')).toBeFocused()
  await expect(addSubcontractorPage.field('phone')).toHaveAttribute('aria-invalid', 'true')

  const footer = page.getByRole('contentinfo')
  await expect(footer.getByRole('link', { name: 'Mon espace', exact: true })).toBeVisible()
  const languageSwitch = page.getByRole('button', { name: fr.switchLanguage })
  await expect(page.locator('html')).toHaveAttribute('lang', 'fr')
  await expect(languageSwitch).not.toHaveAttribute('lang')
  await expect(languageSwitch.getByText('EN', { exact: true })).toHaveAttribute('lang', 'en')
  await languageSwitch.click()
  await expect(page.getByText('Enter a valid email address.')).toBeVisible()
  await expect(addSubcontractorPage.field('email', 'en')).toHaveValue('camille@')
  await expect(footer.getByRole('link', { name: 'My account', exact: true })).toBeVisible()
  await expect(footer.getByRole('heading', { name: 'Contact', exact: true })).toHaveCount(0)
  const brandLink = footer.getByRole('link', { name: 'Reflecto Prestige' })
  await expect(brandLink).toHaveCSS('font-weight', '600')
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

guestTest('a signed-out visitor cannot open the Add Subcontractor form', async ({
  page, addSubcontractorPage,
}) => {
  await addSubcontractorPage.goto()
  await expect(page).toHaveURL('/sign-in')
  await expect(addSubcontractorPage.heading()).toBeHidden()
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
    await expect(addSubcontractorPage.submitButton()).toHaveCSS(
      'box-shadow', subcontractorSubmitShadow[testInfo.project.name],
    )
    await expect(page.getByText(fr.duplicateEmail)).toBeVisible()
    await expect(emailField).toBeFocused()
    expect(await findSubcontractors(duplicate)).toEqual([])

    await page.getByRole('button', { name: fr.switchLanguage }).click()
    await expect(addSubcontractorPage.field('email', 'en')).toHaveAccessibleDescription(
      en.duplicateEmail,
    )
    await expect(page.getByText(en.duplicateEmail)).toBeVisible()
    await expect(addSubcontractorPage.field('email', 'en')).toHaveValue(duplicate)
    const { fullName, formattedPhone } = testSubcontractor
    await expect(addSubcontractorPage.field('fullName', 'en')).toHaveValue(fullName)
    await expect(addSubcontractorPage.field('phone', 'en')).toHaveValue(formattedPhone)
    await addSubcontractorPage.field('email', 'en').fill(replacement)
    await addSubcontractorPage.submit('en')

    await expect(subcontractorRecordPage.heading('en')).toBeFocused()
    await expect(subcontractorRecordPage.invitationStatus('invitationSent', 'en')).toBeVisible()
    expect(await findSubcontractors(replacement)).toMatchObject([
      { active: true, invitation_status: 'SENT' },
    ])
  } finally {
    await deleteSubcontractor(duplicate)
    await deleteSubcontractor(replacement)
  }
})

test('the form shows its fallback when a conflict has an unrecognized field error', async ({
  page, addSubcontractorPage,
}) => {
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

test('the Owner can keep their entries when the email check is unavailable', async ({
  page, addSubcontractorPage,
}) => {
  const email = `camille.${randomUUID()}@lookup-unavailable.example.com`
  const details = formContact(email)
  await addSubcontractorPage.goto()
  await addSubcontractorPage.fillIn(details)

  const response = await addSubcontractorPage.submitAndWaitForResponse()
  expect(response.status()).toBe(503)
  const feedback = page.getByRole('alert')
  await expect(feedback).toHaveText(
    'Nous n’avons pas pu vérifier si cette adresse est disponible. Réessayez plus tard.',
  )

  await page.getByRole('button', { name: fr.switchLanguage }).click()
  await expect(feedback).toHaveText(
    'We could not check whether this email is available. Try again later.',
  )
  await expect(addSubcontractorPage.field('fullName', 'en')).toHaveValue(details.fullName)
  await expect(addSubcontractorPage.field('email', 'en')).toHaveValue(email)
  await expect(addSubcontractorPage.field('phone', 'en')).toHaveValue(details.phone)
  await expect(addSubcontractorPage.submitButton('en')).toBeEnabled()
  expect(await findSubcontractors(email)).toEqual([])
})

test('two requests with the same normalized email create one Subcontractor', async ({
  request,
}) => {
  const email = `camille.${randomUUID()}@example.com`

  try {
    const responses = await Promise.all([
      postSubcontractor(request, ` ${email.toUpperCase()} `),
      postSubcontractor(request, email),
    ])
    expect(responses.map((response) => response.status()).sort()).toEqual([201, 409])
    const conflict = responses.find((response) => response.status() === 409)
    expect(await conflict?.json()).toMatchObject({
      errors: [
        { field: 'email', code: 'subcontractor.email.duplicate', message: en.duplicateEmail },
      ],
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

test('a late Clerk conflict leaves no roster record even when a delete is unavailable', async ({
  request,
}) => {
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

test('a failed commit revokes an invitation whose response was lost', async ({
  request,
}) => {
  const email = `camille.${randomUUID()}@response-lost.example.com`
  const allowCommit = await rejectSubcontractorAtCommit(email)

  try {
    try {
      const rejected = await postSubcontractor(request, email)
      expect(rejected.status()).toBe(500)
      expect(await findSubcontractors(email)).toEqual([])
    } finally {
      await allowCommit()
    }

    const created = await postSubcontractor(request, email)
    expect(created.status()).toBe(201)
    expect(await findSubcontractors(email)).toMatchObject([{ active: true }])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('an email on a guest quote request can still receive an invitation', async ({ request }) => {
  const { windowCount, ...quote } = buildQuoteRequest()

  try {
    const endpoint = process.env.REFLECTOFLOW_TEST_API_URL + '/api/quote-requests'
    const response = await request.post(endpoint, {
      data: {
        ...quote,
        phone: quote.phone.replaceAll('-', ''),
        requestedWindowCount: Number(windowCount),
      },
    })
    expect(response.status(), await response.text()).toBe(201)
    expect(await findQuoteRequests(quote.email)).toMatchObject([{ status: 'SUBMITTED' }])

    const created = await postSubcontractor(request, quote.email)
    expect(created.status()).toBe(201)
    expect(await findSubcontractors(quote.email)).toMatchObject([
      { active: true, invitation_status: 'SENT' },
    ])
  } finally {
    await deleteSubcontractor(quote.email)
    await deleteQuoteRequests([quote.email])
  }
})
