import type { Locator, Page } from '@playwright/test'

export class ScheduledSiteEvaluationsPage {
  readonly rows: Locator

  constructor(private readonly page: Page) {
    this.rows = page.locator('[data-test="scheduled-row"]')
  }

  async open() {
    await this.page.goto('/owner/site-evaluations')
  }

  rowFor(clientName: string): Locator {
    return this.rows.filter({ hasText: clientName })
  }
}
