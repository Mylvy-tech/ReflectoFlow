import { test as base } from '@playwright/test'
import { QuoteRequestPage } from '../page-objects/pages/quote-request.page'

type VisitorFixtures = {
  quoteRequestPage: QuoteRequestPage
}

export const test = base.extend<VisitorFixtures>({
  quoteRequestPage: async ({ page }, use) => {
    await use(new QuoteRequestPage(page))
  },
})

export { expect } from '@playwright/test'
