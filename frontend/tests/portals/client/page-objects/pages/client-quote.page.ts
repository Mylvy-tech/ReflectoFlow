import type { Locator, Page } from '@playwright/test'

// US-18: the signed-in Client's quote
export class ClientQuotePage {
  readonly status: Locator
  readonly total: Locator
  readonly approve: Locator
  readonly nextStep: Locator
  readonly denied: Locator

  constructor(private readonly page: Page) {
    this.status = page.locator('[data-test="client-quote-status"]')
    this.total = page.locator('[data-test="client-quote-total"]')
    this.approve = page.getByRole('button', { name: 'Approuver la soumission' })
    this.nextStep = page.locator('[data-test="client-quote-next-step"]')
    this.denied = page.locator('[data-test="client-quote-denied"]')
  }

  async goto(quoteId: number) {
    await this.page.goto(`/client/quotes/${quoteId}`)
  }
}
