import { randomBytes } from 'node:crypto'
import type { Page } from '@playwright/test'
import { testLinkedSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { countTrackingLinks, insertTrackingLink } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData, linkedSubcontractor, scheduleSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { TrackingPage } from '../../../visitor/page-objects/pages/tracking.page'
import { expect, test as base } from '../../fixtures/subcontractor-pages'

const api = process.env.REFLECTOFLOW_TEST_API_URL
const headers = { Authorization: 'Bearer ' + testCredentials.subcontractorToken }

type Draft = { requestId: string; quoteId: number; client: string; total: string }

const test = base.extend<{ draft: Draft }>({
  draft: async ({ request, page }, use) => {
    const customer = buildSubmittedQuoteRequest('delivery', new Date())
    const { name, email, clerkUserId } = testLinkedSubcontractor
    const assigned = await linkedSubcontractor(name, email, clerkUserId)
    const requestId = await insertQuoteRequest(customer)
    try {
      const start = new Date(Date.now() + 30 * 86_400_000)
      const id = await scheduleSiteEvaluation(requestId, assigned, start, new Date(start.getTime() + 3_600_000))
      const response = await request.patch(`${api}/api/site-evaluations/${id}`, {
        headers,
        data: {
          installationDifficulty: 'Modérée', expectedWorkHours: 2, siteNotes: '',
          windowMeasurements: [{
            location: 'Salon', width: 120, height: 100, lengthUnit: 'cm', quantity: 1,
            surfaceType: 'Fenêtre', recommendedFilm: 'GLARE', materialAmount: null, materialUnit: 'm²',
          }],
        },
      })
      await expect(response).toBeOK()
      const { outcome, draftQuote } = await response.json()
      expect(outcome).toBe('SAVED_QUOTE_READY')
      await page.goto(`/subcontractor/work/${id}/result`)
      await page.getByRole('button', { name: 'Vérifier la soumission' }).click()
      const review = page.locator('.review')
      await expect(review.getByRole('status')).toHaveText(`Soumission nº ${draftQuote.quoteId}`)
      const total = new Intl.NumberFormat('fr-CA', {
        style: 'currency', currency: 'CAD',
      }).format(draftQuote.totalAmount)
      await expect(review.locator('dd').last()).toHaveText(total)
      await use({ requestId, quoteId: draftQuote.quoteId, client: customer.name, total })
    } finally {
      await deleteSiteEvaluationData([customer.email], [])
    }
  },
})

async function send(page: Page, draft: Draft) {
  await page.getByRole('button', { name: 'Envoyer au client' }).click()
  await expect(page.locator('.review p[role=status]')).toHaveText(
    `Envoyer la soumission nº ${draft.quoteId} de ${draft.total} à ${draft.client} par courriel?`,
  )
  await page.getByRole('button', { name: 'Confirmer et envoyer' }).click()
  await expect(page.locator('.review h3')).toHaveText(`Soumission nº ${draft.quoteId} envoyée`)
}

test('subcontractor reviews and confirms delivery to the client', async ({ page, draft }) => {
  await expect(page.getByText('Non envoyée', { exact: true })).toBeVisible()
  await send(page, draft)
  await expect(page.getByText('Terminée et envoyée', { exact: true })).toBeVisible()
  expect(await countTrackingLinks(draft.requestId)).toBe(1)
})

test('refresh and a repeated send cannot issue another tracking link', async ({ page, request, draft }) => {
  await send(page, draft)
  await page.reload()
  const review = page.locator('.review')
  await expect(review.getByRole('status')).toHaveText(`Soumission nº ${draft.quoteId} envoyée`)
  await review.getByRole('button', { name: 'Vérifier la soumission' }).click()
  await expect(review.locator('dd').last()).toHaveText(draft.total)
  await expect(review.getByRole('button')).toHaveCount(0)
  const retry = await request.post(`${api}/api/quotes/${draft.quoteId}/send`, { headers, data: {} })
  await expect(retry).toBeOK()
  expect(await retry.json()).toMatchObject({ alreadySent: true, details: { status: 'SENT' } })
  expect(await countTrackingLinks(draft.requestId)).toBe(1)
})

test('guest tracking shows the sent pricing and expiry without send controls', async ({ page, browser, draft }) => {
  // Reproduce the original request link, whose plaintext is never stored by the API.
  const token = randomBytes(32).toString('base64url')
  await insertTrackingLink(draft.requestId, token, new Date(Date.now() + 86_400_000))
  const review = page.locator('.review')
  const prices = await review.locator('dd').allTextContents()
  expect(prices).toHaveLength(7) // one film line, materials, labour, subtotal, GST, QST and total
  await send(page, draft)
  const expiry = await review.getByText(/^Valide jusqu’au /).innerText()
  const guest = await browser.newPage()
  try {
    const tracking = new TrackingPage(guest)
    await tracking.goto(token)
    await expect(tracking.status).toHaveText('Soumission prête')
    const quote = guest.locator('.review')
    await expect(quote.getByRole('status')).toHaveText(`Soumission nº ${draft.quoteId} envoyée`)
    await expect(quote.locator('dd')).toHaveText(prices)
    await expect(quote.getByText(expiry)).toBeVisible()
    await expect(quote.getByRole('button')).toHaveCount(0)
  } finally {
    await guest.close()
  }
})
