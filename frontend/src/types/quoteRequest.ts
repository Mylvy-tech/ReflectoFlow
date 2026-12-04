export interface QuoteRequestForm {
  name: string
  email: string
  phone: string
  street: string
  city: string
  province: string
  postalCode: string
  projectType: string
  requestedWindowCount: string
  mainObjective: string
  desiredFilm: string
  privacyImportance: string
  projectDescription: string
}

// What is sent to POST /quote-requests
export interface QuoteRequestPayload {
  name: string
  email: string
  phone: string
  street: string
  city: string
  province: string
  postalCode: string
  projectType: string
  requestedWindowCount: number
  mainObjective?: string
  desiredFilm?: string
  privacyImportance?: number
  projectDescription?: string
}

// What the API returns after the request is saved
export interface QuoteRequestResponse {
  quoteRequestId: string
  status: string
  requestedAt: string
}

// One invalid field in a 400 response
export interface FieldError {
  field: string
  message: string
}