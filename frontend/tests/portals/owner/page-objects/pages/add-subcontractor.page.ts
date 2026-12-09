import type { Page } from '@playwright/test'
import type { SubcontractorContact } from '../../../../../src/types/subcontractor'
import { ownerPaths, subcontractorFormLabels } from '../../../../shared/data/uiConstants'

type Language = keyof typeof subcontractorFormLabels

export class AddSubcontractorPage {
  constructor(private readonly page: Page) {}

  async goto() {
    await this.page.goto(ownerPaths.addSubcontractor)
  }

  heading(language: Language = 'fr') {
    return this.page.getByRole('heading', { name: subcontractorFormLabels[language].heading })
  }

  field(name: keyof SubcontractorContact, language: Language = 'fr') {
    return this.page.getByLabel(subcontractorFormLabels[language][name])
  }

  submitButton(language: Language = 'fr') {
    return this.page.getByRole('button', { name: subcontractorFormLabels[language].submit })
  }

  async fillIn(contact: SubcontractorContact, language: Language = 'fr') {
    await this.field('fullName', language).fill(contact.fullName)
    await this.field('email', language).fill(contact.email)
    await this.field('phone', language).fill(contact.phone)
  }

  async submit(language: Language = 'fr') {
    await this.submitButton(language).click()
  }

  async submitAndWaitForResponse(language: Language = 'fr') {
    const [response] = await Promise.all([
      this.page.waitForResponse((response) => response.request().method() === 'POST'
        && response.url().endsWith('/api/subcontractors')),
      this.submit(language),
    ])
    return response
  }
}
