import { test as base } from '@playwright/test'
import { testCredentials } from '../../../shared/data/credentials'
import { MyWorkPage } from '../page-objects/pages/my-work.page'

type SubcontractorFixtures = {
  myWorkPage: MyWorkPage
}

export const test = base.extend<SubcontractorFixtures>({
  page: async ({ page }, use) => {
    await page.addInitScript(({ key, role }) => sessionStorage.setItem(key, role), {
      key: testCredentials.roleKey,
      role: testCredentials.subcontractorRole,
    })
    await use(page)
  },
  myWorkPage: async ({ page }, use) => {
    await use(new MyWorkPage(page))
  },
})

export { expect } from '@playwright/test'
