import type { Locator, Page } from '@playwright/test'

// US-63: the public home page
export class HomePage {
  readonly services: Locator
  readonly requestQuoteButton: Locator

  constructor(readonly page: Page) {
    this.services = page.locator('[data-test="home-service"]')
    this.requestQuoteButton = page.locator('[data-test="home-request-quote"]')
  }

  async goto() {
    await this.page.goto('/')
  }
}
