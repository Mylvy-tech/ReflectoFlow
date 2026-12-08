import { test as base } from '@playwright/test'
import { NewQuoteRequestsPage } from '../page-objects/pages/new-quote-requests.page'

type NewQuoteRequestsFixtures = {
  newQuoteRequestsPage: NewQuoteRequestsPage
}

export const test = base.extend<NewQuoteRequestsFixtures>({
  newQuoteRequestsPage: async ({ page }, use) => {
    await use(new NewQuoteRequestsPage(page))
  },
})

export { expect } from '@playwright/test'
