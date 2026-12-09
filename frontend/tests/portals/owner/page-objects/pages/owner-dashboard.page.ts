import type { Locator, Page } from '@playwright/test'
import { ownerPaths, subcontractorFormLabels } from '../../../../shared/data/uiConstants'

export class OwnerDashboardPage {
  readonly addSubcontractorLink: Locator
  readonly reviewRequestsLink: Locator

  constructor(private readonly page: Page) {
    this.addSubcontractorLink = page.getByRole('link', { name: subcontractorFormLabels.fr.heading })
    this.reviewRequestsLink = page.getByRole('link', { name: 'Examiner les demandes' })
  }

  async goto() {
    await this.page.goto(ownerPaths.dashboard)
  }

  recordLink(id: number, language: keyof typeof subcontractorFormLabels = 'fr') {
    return this.page.getByRole('link', { name: subcontractorFormLabels[language].viewRecord })
      .and(this.page.locator(`a[href="${ownerPaths.subcontractorRecord(id)}"]`))
  }

  waitForInvitationList() {
    return this.page.waitForResponse((response) => response.request().method() === 'GET'
      && response.url().endsWith('/api/subcontractors/invitations/to-retry'))
  }
}
