import { testCredentials } from '../../../shared/data/credentials'
import { test as base } from './base-pages'

export const ownerTest = base.extend({
  page: async ({ page }, use, testInfo) => {
    if (testInfo.project.name === 'chromium') {
      await page.setViewportSize({ width: 1440, height: 1000 })
    }
    await page.addInitScript(({ key, role }) => sessionStorage.setItem(key, role), {
      key: testCredentials.roleKey,
      role: testCredentials.ownerRole,
    })
    await use(page)
  },
})

export { expect } from '@playwright/test'
