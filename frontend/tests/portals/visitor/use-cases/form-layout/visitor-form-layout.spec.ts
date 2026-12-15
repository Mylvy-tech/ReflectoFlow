// US-66: the quote request form uses the shared form layout
import { test } from '../../fixtures/base-pages'
import {
  desktop, expectCenteredCard, expectFullWidthCard, expectReadableContrast, phone,
} from '../../../../shared/utils/form-layout'

test('the quote form is a centered card on a computer, with readable text', async ({ page, quoteRequestPage }) => {
  await page.setViewportSize(desktop)
  await quoteRequestPage.goto()

  await expectCenteredCard(page)
  await expectReadableContrast(page)
})

test('the quote form takes the full width on a phone', async ({ page, quoteRequestPage }) => {
  await page.setViewportSize(phone)
  await quoteRequestPage.goto()

  await expectFullWidthCard(page)
})
