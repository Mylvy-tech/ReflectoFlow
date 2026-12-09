import { AssignSiteEvaluationPage } from '../page-objects/pages/assign-site-evaluation.page'
import { NewQuoteRequestsPage } from '../page-objects/pages/new-quote-requests.page'
import { ownerTest } from './auth-fixtures'

type SiteEvaluationFixtures = {
  assignPage: AssignSiteEvaluationPage
  newQuoteRequestsPage: NewQuoteRequestsPage
}

export const test = ownerTest.extend<SiteEvaluationFixtures>({
  assignPage: async ({ page }, use) => {
    await use(new AssignSiteEvaluationPage(page))
  },
  newQuoteRequestsPage: async ({ page }, use) => {
    await use(new NewQuoteRequestsPage(page))
  },
})

export { expect } from '@playwright/test'
