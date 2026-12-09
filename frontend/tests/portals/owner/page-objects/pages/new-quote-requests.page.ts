import type { Locator, Page } from '@playwright/test'
import { clerk, setupClerkTestingToken } from '@clerk/testing/playwright'

export type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

const SIGN_IN_PATH = '/quote-request'
const PAGE_PATH = '/owner/quote-requests'

export class NewQuoteRequestsPage {
  readonly rows: Locator
  readonly emptyNotice: Locator

  constructor(private readonly page: Page) {
    this.rows = page.locator('[data-test="new-request-row"]')
    this.emptyNotice = page.locator('[data-test="new-requests-empty"]')
  }

  async signInAs(role: Role) {
    const email = process.env[`E2E_${role}_EMAIL`]?.trim()
    if (!email) {
      throw new Error(`E2E_${role}_EMAIL is missing.`)
    }

    await setupClerkTestingToken({ page: this.page })
    await this.page.goto(SIGN_IN_PATH)
    await clerk.loaded({ page: this.page })
    await clerk.signIn({ page: this.page, emailAddress: email })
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
