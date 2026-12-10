import type { Locator, Page } from '@playwright/test'

export class AssignSiteEvaluationPage {
  readonly startsAt: Locator
  readonly submitButton: Locator
  readonly success: Locator
  readonly subcontractorError: Locator
  readonly startsAtError: Locator

  constructor(private readonly page: Page) {
    this.startsAt = page.locator('#startsAt')
    this.submitButton = page.locator('form button[type="submit"]')
    this.success = page.locator('[data-test="assign-success"]')
    this.subcontractorError = page.locator('#subcontractorId-error')
    this.startsAtError = page.locator('#startsAt-error')
  }

  async goto(quoteRequestId: string) {
    await this.page.goto(`/owner/quote-requests/${quoteRequestId}/site-evaluation`)
  }

  async assign(subcontractorName: string, startsAt: string) {
    await this.page.getByRole('radio', { name: subcontractorName }).check()
    await this.startsAt.fill(startsAt)
    await this.submitButton.click()
  }
}
