import type { Locator, Page } from '@playwright/test'

export class AssignSiteEvaluationPage {
  readonly date: Locator
  readonly calendarToggle: Locator
  readonly time: Locator
  readonly calendar: Locator
  readonly submitButton: Locator
  readonly success: Locator
  readonly subcontractorError: Locator
  readonly startsAtError: Locator

  constructor(private readonly page: Page) {
    this.date = page.locator('#startsAt')
    this.calendarToggle = page.locator('#startsAt-calendar-toggle')
    this.time = page.locator('#startsAt-time')
    this.calendar = page.locator('#startsAt-calendar')
    this.submitButton = page.locator('form button[type="submit"]')
    this.success = page.locator('[data-test="assign-success"]')
    this.subcontractorError = page.locator('#subcontractorId-error')
    this.startsAtError = page.locator('#startsAt-time-error')
  }

  async goto(quoteRequestId: string) {
    await this.page.goto(`/owner/quote-requests/${quoteRequestId}/site-evaluation`)
  }

  async pickDate(date: Date) {
    await this.calendarToggle.click()
    const year = this.calendar.getByRole('combobox', { name: 'Année' })
    if (await year.inputValue() !== String(date.getFullYear())) {
      await year.selectOption(String(date.getFullYear()))
    }
    await this.calendar.getByRole('combobox', { name: 'Mois' }).selectOption(String(date.getMonth()))
    const label = new Intl.DateTimeFormat('fr-CA', { dateStyle: 'long' }).format(date)
    await this.calendar.getByRole('button', { name: label, exact: true }).click()
  }

  async assign(subcontractorName: string, startsAt: Date) {
    await this.page.getByRole('radio', { name: subcontractorName }).check()
    await this.pickDate(startsAt)
    await this.time.fill(frenchTime(startsAt))
    await this.submitButton.click()
  }
}

export function frenchTime(date: Date): string {
  return `${date.getHours()} h ${String(date.getMinutes()).padStart(2, '0')}`
}
