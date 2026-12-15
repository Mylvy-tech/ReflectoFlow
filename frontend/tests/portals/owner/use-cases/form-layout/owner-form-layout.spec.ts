// US-66: the Owner forms use the shared form layout
import { buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { ownerPaths } from '../../../../shared/data/uiConstants'
import {
  desktop, expectCenteredCard, expectFullWidthCard, expectReadableContrast, phone,
} from '../../../../shared/utils/form-layout'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import { deleteSiteEvaluationData } from '../../../../shared/utils/site-evaluation-database'
import { test } from '../../fixtures/site-evaluation-pages'

const quoteRequestEmails: string[] = []

test.afterEach(async () => {
  await deleteSiteEvaluationData(quoteRequestEmails.splice(0), [])
})

test('the add Subcontractor form is a centered card on a computer and full width on a phone', async ({ page }) => {
  await page.setViewportSize(desktop)
  await page.goto(ownerPaths.addSubcontractor)
  await expectCenteredCard(page)
  await expectReadableContrast(page)

  await page.setViewportSize(phone)
  await expectFullWidthCard(page)
})

test('the assign evaluation form is a centered card on a computer and full width on a phone', async ({ page, assignPage }) => {
  const request = buildSubmittedQuoteRequest('form-layout', new Date())
  quoteRequestEmails.push(request.email)
  const id = await insertQuoteRequest(request)

  await page.setViewportSize(desktop)
  await assignPage.goto(id)
  await expectCenteredCard(page)
  await expectReadableContrast(page)

  await page.setViewportSize(phone)
  await expectFullWidthCard(page)
})
