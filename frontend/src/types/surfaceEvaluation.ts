import type { DraftQuoteSummary } from './subcontractorWork'

export const recommendedFilms = [
  'SOLAR', 'PRIVACY', 'DECORATIVE', 'SECURITY', 'HEAT', 'GLARE', 'UV', 'APPEARANCE',
] as const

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
  | {
      outcome: 'SAVED_QUOTE_FAILED'
      completedAt: string
      draftQuote: null
      failureCode: string | null
      failureDetail: string | null
      failureMessage?: string | null
    }
  | {
      outcome: 'SAVED_QUOTE_READY'
      completedAt: string
      draftQuote: DraftQuoteSummary
      failureCode?: null
      failureDetail?: null
      failureMessage?: null
    }