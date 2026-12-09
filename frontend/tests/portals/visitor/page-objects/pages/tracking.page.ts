import type { Locator, Page } from '@playwright/test'

// The tracking page (UC-02), opened from the link in the email
export class TrackingPage {
  readonly reference: Locator
  readonly status: Locator
  readonly expired: Locator
  readonly invalid: Locator
  readonly contact: Locator

  constructor(private readonly page: Page) {
    this.reference = page.locator('[data-test="tracking-reference"]')
    this.status = page.locator('[data-test="tracking-status"]')
    this.expired = page.locator('[data-test="tracking-expired"]')
    this.invalid = page.locator('[data-test="tracking-invalid"]')
    this.contact = page.locator('[data-test="tracking-contact"]')
  }

  async goto(token: string) {
    await this.page.goto(`/track/${token}`)
  }
}
