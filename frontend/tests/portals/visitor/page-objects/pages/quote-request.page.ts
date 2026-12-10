
import type { Locator, Page } from '@playwright/test'
import type { QuoteRequestData } from '../../../../shared/data/quote-request.data'

// The quote request form (UC-01). The fields are found by their ids, so the tests
// do not depend on the language of the page.
export class QuoteRequestPage {
  readonly submitButton: Locator
  readonly generalError: Locator
  readonly confirmationTitle: Locator
  readonly reference: Locator
  readonly newRequestButton: Locator

  constructor(readonly page: Page) {
    this.submitButton = page.locator('[data-test="submit"]')
    this.generalError = page.locator('[data-test="general-error"]')
    this.confirmationTitle = page.locator('#confirmation-title')
    this.reference = page.locator('[data-test="reference"]')
    this.newRequestButton = page.locator('[data-test="new-request"]')
  }

  async goto() {
    await this.page.goto('/quote-request')
  }

  async fillIn(data: QuoteRequestData) {
    await this.field('name').fill(data.name)
    await this.field('email').fill(data.email)
    await this.field('phone').fill(data.phone)
    await this.field('street').fill(data.street)
    await this.field('city').fill(data.city)
    await this.field('province').selectOption(data.province)
    await this.field('postalCode').fill(data.postalCode)
    await this.field('projectType').selectOption(data.projectType)
    await this.field('requestedWindowCount').fill(data.windowCount)
  }

  async submit() {
    await this.submitButton.click()
  }

  async startNewRequest() {
    await this.newRequestButton.click()
  }

  // The input of a field, for example field('email')
  field(name: string): Locator {
    return this.page.locator(`#field-${name}`)
  }

  // The message shown next to a field, for example errorFor('email')
  errorFor(name: string): Locator {
    return this.page.locator(`#field-${name}-error`)
  }
}
