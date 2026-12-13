import type { Locator, Page } from '@playwright/test'

export class MyWorkPage {
  readonly items: Locator
  readonly notifications: Locator
  readonly emptyNotice: Locator

  constructor(private readonly page: Page) {
    this.items = page.locator('[data-test="work-item"]')
    this.notifications = page.locator('[data-test="work-notification"]')
    this.emptyNotice = page.locator('[data-test="work-empty"]')
  }

  async open() {
    await this.page.goto('/subcontractor/work')
  }

  async openDetails(siteEvaluationId: number) {
    await this.page.goto(`/subcontractor/work/${siteEvaluationId}`)
  }

  itemFor(clientName: string): Locator {
    return this.items.filter({ hasText: clientName })
  }

  notificationAt(street: string): Locator {
    return this.notifications.filter({ hasText: street })
  }
}
