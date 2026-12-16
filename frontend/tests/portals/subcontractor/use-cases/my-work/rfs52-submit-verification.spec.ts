
import { randomUUID } from 'node:crypto'
import { testLinkedSubcontractor } from '../../../../shared/data/accountDetails'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import { deleteSiteEvaluationData, linkedSubcontractor, scheduleSiteEvaluation } from '../../../../shared/utils/site-evaluation-database'
import { query } from '../../../../shared/utils/database'
import { expect, test } from '../../fixtures/subcontractor-pages'

test('rejects missing and nonpositive values and submits the corrected evaluation', async ({ page, myWorkPage }, info) => {
  test.setTimeout(75_000)
  if (info.project.name === 'chromium') await page.setViewportSize({ width: 1440, height: 980 })
  const customer = buildSubmittedQuoteRequest('submission-' + randomUUID().slice(0, 8), new Date())
  const assigned = await linkedSubcontractor(testLinkedSubcontractor.name, testLinkedSubcontractor.email, testLinkedSubcontractor.clerkUserId)
  const starts = new Date(Date.now() + 30 * 86_400_000)
  const quoteRequest = await insertQuoteRequest(customer)

  try {
    const id = await scheduleSiteEvaluation(quoteRequest, assigned, starts, new Date(starts.getTime() + 3_600_000))
    await myWorkPage.open()
    await myWorkPage.itemFor(customer.name).getByRole('link', { name: 'Voir les détails' }).click()
    await page.getByRole('button', { name: 'Consigner l’évaluation' }).click()

    for (const location of ['Salon', 'Garage', 'Sous-sol']) {
      await page.getByRole('button', { name: 'Ajouter une surface' }).click()
      await page.locator('#surface-location').fill(location)
      await page.locator('#surface-width').fill('126')
      await page.locator('#surface-height').fill('118')
      await page.locator('#surface-quantity').fill('2')
      await page.locator('#surface-recommendedFilm').selectOption('GLARE')
      await page.getByRole('button', { name: 'Ajouter une surface' }).click()
    }

    await page.getByRole('button', { name: 'Continuer', exact: true }).click()
    await page.getByRole('button', { name: 'Vérifier l’évaluation', exact: true }).click()
    await expect(page.locator('#evaluation-hours-error')).toHaveText('Indiquez le temps de travail prévu en heures.')
    await expect(page.locator('#evaluation-hours')).toBeFocused()
    await page.locator('#evaluation-difficulty').fill('Modérée')
    await page.locator('#evaluation-hours').fill('2,5')
    await page.locator('#evaluation-notes').fill('Prévoir un escabeau.')
    await page.screenshot({ path: info.outputPath('installation-fr.png'), fullPage: true })

    await page.getByRole('button', { name: /Passer.*anglais/ }).click()
    await expect(page.getByRole('heading', { name: 'Installation details' })).toBeVisible()
    await page.screenshot({ path: info.outputPath('installation-en.png'), fullPage: true })
    await page.getByRole('button', { name: 'Review evaluation' }).click()
    await expect(page.getByRole('heading', { name: 'Review evaluation' })).toBeVisible()
    await expect(page.locator('.recorded-surfaces li')).toHaveCount(3)
    await page.screenshot({ path: info.outputPath('review-en.png'), fullPage: true })

    await page.getByRole('button', { name: 'Switch to French' }).click()
    await expect(page.getByRole('heading', { name: 'Vérifier l’évaluation' })).toBeVisible()
    await page.screenshot({ path: info.outputPath('review-fr.png'), fullPage: true })

    let submits = 0
    await page.route('**/api/site-evaluations/' + id, async route => {
      if (route.request().method() !== 'PATCH' || submits++ > 0) return route.continue()

      const payload = route.request().postDataJSON()
      payload.windowMeasurements[1].width = 0
      const response = await route.fetch({ postData: payload })
      await route.fulfill({ response })
    })

    const invalidSubmission = page.waitForResponse(res =>
      res.url().endsWith('/api/site-evaluations/' + id) && res.request().method() === 'PATCH'
    )

    await page.getByRole('button', { name: 'Soumettre l’évaluation' }).click()
    expect((await invalidSubmission).status()).toBe(400)
    await expect(page.locator('#surface-width')).toBeFocused()
    await expect(page.locator('#surface-location')).toHaveValue('Garage')
    await expect(page.locator('#surface-width-error')).toHaveText('Entrez une largeur supérieure à 0.')

    await page.locator('#surface-width').fill('130')
    await page.getByRole('button', { name: 'Enregistrer les modifications' }).click()
    await page.getByRole('button', { name: 'Continuer', exact: true }).click()
    await expect(page.locator('#evaluation-notes')).toHaveValue('Prévoir un escabeau.')
    await page.getByRole('button', { name: 'Vérifier l’évaluation', exact: true }).click()

    const responsePromise = page.waitForResponse(res =>
      res.url().endsWith('/api/site-evaluations/' + id) && res.request().method() === 'PATCH'
    )

    await page.getByRole('button', { name: 'Soumettre l’évaluation' }).click()

    const response = await responsePromise

    expect(await response.json()).toMatchObject({
      outcome: 'SAVED_QUOTE_READY',
      draftQuote: {
        quoteId: expect.any(Number),
        status: 'DRAFT',
        totalAmount: expect.any(Number),
      },
      completedAt: expect.any(String),
    })

    await expect(page).toHaveURL(new RegExp(`/subcontractor/work/${id}/result$`))

    const rows = await query<{ status: string; width_cm: string }>(
      'SELECT e.status, w.width_cm FROM site_evaluations e JOIN windows w ON w.site_evaluation_id = e.id WHERE e.id = $1 ORDER BY w.id',
      [id]
    )

    expect(rows).toEqual([
      { status: 'COMPLETED', width_cm: '126.00' },
      { status: 'COMPLETED', width_cm: '130.00' },
      { status: 'COMPLETED', width_cm: '126.00' },
    ])
  } finally {
    await deleteSiteEvaluationData([customer.email], [])
  }
})
