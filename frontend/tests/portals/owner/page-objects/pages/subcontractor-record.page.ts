import type { Page } from '@playwright/test'
import { ownerPaths, subcontractorFormLabels } from '../../../../shared/data/uiConstants'

type Language = keyof typeof subcontractorFormLabels

export class SubcontractorRecordPage {
  constructor(private readonly page: Page) {}

  async goto(id: number) {
    await this.page.goto(ownerPaths.subcontractorRecord(id))
  }

  async waitForRecord(id: number) {
    await this.page.waitForURL(ownerPaths.subcontractorRecord(id))
  }

  heading(language: Language = 'fr') {
    return this.page.getByRole('heading', { name: subcontractorFormLabels[language].added })
  }

  invitationStatus(status: 'invitationSent' | 'invitationNeedsRetry', language: Language = 'fr') {
    return this.page.getByRole('heading', { name: subcontractorFormLabels[language][status] })
  }

  retryButton(language: Language = 'fr') {
    const name = subcontractorFormLabels[language].retryInvitation
    return this.page.getByRole('button', { name })
  }

  sendingButton(language: Language = 'fr') {
    const name = subcontractorFormLabels[language].sendingInvitation
    return this.page.getByRole('button', { name })
  }

  errorMessage() {
    return this.page.getByRole('alert')
  }

  async returnToDashboard(language: Language = 'fr') {
    const name = subcontractorFormLabels[language].backToDashboard
    await this.page.getByRole('link', { name }).click()
  }
}
