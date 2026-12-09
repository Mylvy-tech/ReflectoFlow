import { NewQuoteRequestsPage } from '../page-objects/pages/new-quote-requests.page'
import { ownerTest } from './auth-fixtures'

type NewQuoteRequestsFixtures = {
  newQuoteRequestsPage: NewQuoteRequestsPage
}

export const test = ownerTest.extend<NewQuoteRequestsFixtures>({
  newQuoteRequestsPage: async ({ page }, use) => {
    await use(new NewQuoteRequestsPage(page))
  },
})

export { expect } from '@playwright/test'
