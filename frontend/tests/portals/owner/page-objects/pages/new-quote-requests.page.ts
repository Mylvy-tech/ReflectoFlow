import type { Locator, Page } from '@playwright/test'

const PAGE_PATH = '/owner/quote-requests'

export class NewQuoteRequestsPage {
  readonly rows: Locator
  readonly emptyNotice: Locator

  constructor(private readonly page: Page) {
    this.rows = page.locator('[data-test="new-request-row"]')
    this.emptyNotice = page.locator('[data-test="new-requests-empty"]')
  }

  async open() {
    await this.page.goto(PAGE_PATH)
  }

  rowFor(clientName: string): Locator {
    return this.rows.filter({ hasText: clientName })
  }

  dateOf(row: Locator): Locator {
    return row.locator('[data-test="new-request-date"]')
  }
}
