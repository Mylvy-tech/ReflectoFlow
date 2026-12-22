import { test as base } from '@playwright/test'
import { testCredentials } from '../../../shared/data/credentials'
import { TrackingPage } from '../../visitor/page-objects/pages/tracking.page'
import { ClientQuotePage } from '../page-objects/pages/client-quote.page'

type ClientFixtures = {
  trackingPage: TrackingPage
  clientQuotePage: ClientQuotePage
}

// Every page is opened by a signed-in Client
export const test = base.extend<ClientFixtures>({
  page: async ({ page }, use) => {
    await page.addInitScript(({ key, role }) => sessionStorage.setItem(key, role), {
      key: testCredentials.roleKey,
      role: testCredentials.clientRole,
    })
    await use(page)
  },
  trackingPage: async ({ page }, use) => {
    await use(new TrackingPage(page))
  },
  clientQuotePage: async ({ page }, use) => {
    await use(new ClientQuotePage(page))
  },
})

export { expect } from '@playwright/test'
