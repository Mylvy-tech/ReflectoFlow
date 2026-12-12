export const recommendedFilms = [
  'SOLAR', 'PRIVACY', 'DECORATIVE', 'SECURITY', 'HEAT', 'GLARE', 'UV', 'APPEARANCE',
] as const

export interface AssignedSiteEvaluation {
  type: 'SITE_EVALUATION'
  id: number
  quoteRequestId: string
  clientName: string
  clientPhone: string
  street: string
  city: string
  province: string
  postalCode: string
  startsAt: string
  endsAt: string
  status: 'IN_PROGRESS' | 'COMPLETED'
}

export interface SurfaceInput {
  location: string
  width: number
  height: number
  lengthUnit: 'cm'
  quantity: number
  surfaceType: string
  recommendedFilm: (typeof recommendedFilms)[number]
  materialAmount: number | null
  materialUnit: 'm²'
}

export interface InstallationDetails {
  installationDifficulty: string
  expectedWorkHours: number
  siteNotes: string
}

export interface SubmissionPayload extends InstallationDetails {
  windowMeasurements: SurfaceInput[]
}

export type SubmissionResult =
  | { outcome: 'INVALID_DETAILS'; fieldErrors: Record<string, string> }
  | { outcome: 'SAVED_QUOTE_FAILED'; completedAt: string; draftQuote: null }
  | {
    outcome: 'SAVED_QUOTE_READY'
    completedAt: string
    draftQuote: { quoteId: number; totalAmount: number; status: string }
  }
