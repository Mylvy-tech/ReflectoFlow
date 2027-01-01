import type { Locator, Page } from '@playwright/test'

export class AvailabilityPage {
  readonly items: Locator
  readonly date: Locator
  readonly startTime: Locator
  readonly endTime: Locator
  readonly add: Locator

  constructor(private readonly page: Page) {
    this.items = page.locator('[data-test="availability-item"]')
    this.date = page.locator('input[name="date"]')
    this.startTime = page.locator('input[name="startTime"]')
    this.endTime = page.locator('input[name="endTime"]')
    this.add = page.getByRole('button', { name: 'Ajouter la plage horaire' })
  }

  async open() {
    await this.page.goto('/subcontractor/availability')
  }

  async addSlot(date: string, startTime: string, endTime: string) {
    await this.date.fill(date)
    await this.startTime.fill(startTime)
    await this.endTime.fill(endTime)
    await this.add.click()
  }

  itemOn(day: string): Locator {
    return this.items.filter({ hasText: day })
  }

  fieldError(field: 'date' | 'startTime' | 'endTime'): Locator {
    return this.page.locator(`#availability-${field}-error`)
  }
}
