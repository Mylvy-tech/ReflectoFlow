import { test as base } from '@playwright/test'
import { AddSubcontractorPage } from '../page-objects/pages/add-subcontractor.page'
import { OwnerDashboardPage } from '../page-objects/pages/owner-dashboard.page'
import { SubcontractorRecordPage } from '../page-objects/pages/subcontractor-record.page'

type OwnerFixtures = {
  addSubcontractorPage: AddSubcontractorPage
  dashboardPage: OwnerDashboardPage
  subcontractorRecordPage: SubcontractorRecordPage
}

export const test = base.extend<OwnerFixtures>({
  addSubcontractorPage: async ({ page }, use) => {
    await use(new AddSubcontractorPage(page))
  },
  dashboardPage: async ({ page }, use) => {
    await use(new OwnerDashboardPage(page))
  },
  subcontractorRecordPage: async ({ page }, use) => {
    await use(new SubcontractorRecordPage(page))
  },
})

export { expect } from '@playwright/test'
