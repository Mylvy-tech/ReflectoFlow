import { randomUUID } from 'node:crypto'
import type { SavedSubcontractor } from '../../../../../src/types/subcontractor'
import { testSubcontractor } from '../../../../shared/data/accountDetails'
import { subcontractorFormLabels } from '../../../../shared/data/uiConstants'
import { deleteSubcontractor, findSubcontractors } from '../../../../shared/utils/database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'
import { postSubcontractor, retrySubcontractorInvitation } from '../../fixtures/subcontractor-api'

test('the Owner reopens a failed invitation after reload and sends it from the same record', async ({
  page, dashboardPage, addSubcontractorPage, subcontractorRecordPage,
}) => {
  const email = `camille.${randomUUID()}@retry-succeeds.example.com`

  try {
    await dashboardPage.goto()
    await dashboardPage.addSubcontractorLink.click()
    await addSubcontractorPage.fillIn({ fullName: testSubcontractor.fullName, email, phone: testSubcontractor.formattedPhone })
    const created = await addSubcontractorPage.submitAndWaitForResponse()
    expect(created.status()).toBe(201)
    const saved = await created.json() as SavedSubcontractor
    expect(saved.invitationStatus).toBe('FAILED')
    await subcontractorRecordPage.waitForRecord(saved.id)
    await expect(subcontractorRecordPage.invitationStatus('invitationNeedsRetry')).toBeVisible()

    await subcontractorRecordPage.returnToDashboard()
    await page.reload()
    const recordLink = dashboardPage.recordLink(saved.id)
    await expect(recordLink).toBeVisible()
    await recordLink.click()
    await subcontractorRecordPage.waitForRecord(saved.id)
    await page.reload()
    await expect(subcontractorRecordPage.retryButton()).toBeVisible()
    await expect(page.getByText(email, { exact: true })).toBeVisible()
    await page.getByRole('button', { name: subcontractorFormLabels.fr.switchLanguage }).click()
    await expect(subcontractorRecordPage.invitationStatus('invitationNeedsRetry', 'en')).toBeVisible()

    const retryPath = `/api/subcontractors/${saved.id}/invitation/retry`
    let releaseRetry!: () => void
    const holdRetry = new Promise<void>((release) => { releaseRetry = release })
    await page.route(`**${retryPath}`, async (route) => {
      if (route.request().method() === 'POST') await holdRetry
      await route.continue()
    })
    try {
      await subcontractorRecordPage.retryButton('en').focus()
      await page.keyboard.press('Enter')
      await expect(subcontractorRecordPage.sendingButton('en')).toBeDisabled()
      await expect(subcontractorRecordPage.sendingButton('en')).toBeFocused()
    } finally {
      releaseRetry()
    }

    await expect(subcontractorRecordPage.invitationStatus('invitationSent', 'en')).toBeVisible()
    expect(await findSubcontractors(email)).toMatchObject([{ id: saved.id, active: true, invitation_status: 'SENT' }])
    const [retryList] = await Promise.all([
      dashboardPage.waitForInvitationList(),
      subcontractorRecordPage.returnToDashboard('en'),
    ])
    expect(retryList.ok()).toBe(true)
    expect(await retryList.json()).not.toContainEqual(expect.objectContaining({ id: saved.id }))
    await expect(dashboardPage.recordLink(saved.id, 'en')).toHaveCount(0)
  } finally {
    await deleteSubcontractor(email)
  }
})

test('a retry that fails again announces the failure and keeps keyboard focus', async ({
  page, request, subcontractorRecordPage,
}) => {
  const email = `camille.${randomUUID()}@delivery-fails.example.com`

  try {
    const created = await postSubcontractor(request, email)
    expect(created.status()).toBe(201)
    const saved = await created.json() as SavedSubcontractor
    await subcontractorRecordPage.goto(saved.id)

    const retry = subcontractorRecordPage.retryButton()
    await retry.focus()
    await page.keyboard.press('Enter')

    await expect(subcontractorRecordPage.retryError()).toHaveText(subcontractorFormLabels.fr.retryFailed)
    await expect(retry).toBeEnabled()
    await expect(retry).toBeFocused()
    expect(await findSubcontractors(email)).toMatchObject([{ id: saved.id, active: true, invitation_status: 'FAILED' }])
  } finally {
    await deleteSubcontractor(email)
  }
})

test('concurrent retries reuse the Clerk invitation whose response was lost', async ({ request }) => {
  const email = `camille.${randomUUID()}@response-lost.example.com`

  try {
    const created = await postSubcontractor(request, email)
    expect(created.status()).toBe(201)
    const saved = await created.json() as SavedSubcontractor
    expect(saved.invitationStatus).toBe('FAILED')

    const retries = await Promise.all([
      retrySubcontractorInvitation(request, saved.id),
      retrySubcontractorInvitation(request, saved.id),
    ])
    for (const retried of retries) {
      expect(retried.status()).toBe(200)
      expect(await retried.json()).toMatchObject({ id: saved.id, invitationStatus: 'SENT' })
    }
    expect(await findSubcontractors(email)).toMatchObject([{
      id: saved.id, active: true, invitation_status: 'SENT', clerk_invitation_id: `inv_lost_${saved.id}`,
    }])
  } finally {
    await deleteSubcontractor(email)
  }
})
