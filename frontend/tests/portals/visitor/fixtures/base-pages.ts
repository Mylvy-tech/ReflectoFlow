import { test as base } from '@playwright/test'
import { QuoteRequestPage } from '../page-objects/pages/quote-request.page'
import { TrackingPage } from '../page-objects/pages/tracking.page'
import { HomePage } from '../page-objects/pages/home.page'

type VisitorFixtures = {
  quoteRequestPage: QuoteRequestPage
  trackingPage: TrackingPage
  homePage: HomePage
}

export const test = base.extend<VisitorFixtures>({
  quoteRequestPage: async ({ page }, use) => {
    await use(new QuoteRequestPage(page))
  },
  trackingPage: async ({ page }, use) => {
    await use(new TrackingPage(page))
  },
  homePage: async ({ page }, use) => {
    await use(new HomePage(page))
  },
})

export { expect } from '@playwright/test'
