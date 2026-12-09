import type { QuoteRequestRow } from '../utils/quote-request-database'

export interface QuoteRequestData {
  name: string
  email: string
  phone: string
  street: string
  city: string
  province: string
  postalCode: string
  projectType: string
  windowCount: string
}

// A valid request with an email that no other test run uses, so a test can find its own row
export function buildQuoteRequest(): QuoteRequestData {
  const unique = `${Date.now()}-${Math.floor(Math.random() * 100000)}`

  return {
    name: 'Marie Tremblay',
    email: `e2e-${unique}@example.com`,
    phone: '514-555-1234',
    street: '123 Rue Principale',
    city: 'Chambly',
    province: 'QC',
    postalCode: 'J3L 1A1',
    projectType: 'RESIDENTIAL',
    windowCount: '6',
  }
}

export function buildSubmittedQuoteRequest(label: string, requestedAt: Date): QuoteRequestRow {
  const unique = `${Date.now()}-${Math.floor(Math.random() * 100000)}`

  return {
    name: `E2E ${label} ${unique}`,
    email: `e2e-owner-${unique}@example.com`,
    phone: '5145551234',
    street: '123 Rue Principale',
    city: 'Chambly',
    province: 'QC',
    postalCode: 'J3L 1A1',
    projectType: 'RESIDENTIAL',
    windowCount: 1,
    status: 'SUBMITTED',
    requestedAt,
  }
}
