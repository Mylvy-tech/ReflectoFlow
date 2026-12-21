
export interface AssignedWork {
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
  quoteStatus?: QuoteOutcomeStatus
  completedRecord?: CompletedSiteEvaluationRecord | null
}

export type QuoteOutcomeStatus =
  | 'DRAFT_READY'
  | 'SENT'
  | 'CALCULATION_FAILED'
  | 'UNKNOWN'
export interface QuoteLineItem {
  description: string
  quantity: number
  unit: string
  unitPrice: number
  lineTotal: number
}
export interface DraftQuoteSummary {
  quoteId: number
  materialAmount: number
  labourAmount: number
  subtotal: number
  gstRate: number
  gstAmount: number
  qstRate: number
  qstAmount: number
  totalAmount: number
  labourHours: number
  hourlyRate: number
  status: string
  lineItems?: QuoteLineItem[]
}

export interface QuoteBreakdownData {
  details: DraftQuoteSummary
  lines: { filmType: string; areaSqm: number; pricePerSqm: number; lineTotal: number }[]
}

export interface QuoteReviewData extends QuoteBreakdownData {
  alreadySent?: boolean
  emailFailed?: boolean
  expiresAt: string | null
}

export interface QuoteOutcome {
  status: QuoteOutcomeStatus
  draftQuote: DraftQuoteSummary | null
  failureCode?: string | null
  failureDetail?: string | null
  failureMessage?: string | null
  sentQuote?: { quoteId: number; sentAt: string; expiresAt: string }
}
export interface WindowMeasurement {
  id: number
  location: string
  width: number
  height: number
  quantity: number
  surfaceType: string
  recommendedFilm: string
  materialAmount: number | null
  materialUnit: string
}

export interface CompletedSiteEvaluationRecord {
  completedAt: string
  installationDifficulty: string
  expectedWorkHours: number
  siteNotes: string
  windowMeasurements: WindowMeasurement[]
  quoteOutcome: QuoteOutcome
}

export interface WorkNotification {
  id: number
  kind: 'RESCHEDULED' | 'REASSIGNED'
  siteEvaluationId: number
  street: string
  city: string
  province: string
  postalCode: string
  previousStartsAt: string
  newStartsAt: string | null
  createdAt: string
}

export type SubmissionOutcome = 'SAVED_QUOTE_READY' | 'SAVED_QUOTE_FAILED'

export interface SiteEvaluationSubmissionResponse {
  outcome: SubmissionOutcome
  completedAt: string
  draftQuote: DraftQuoteSummary | null
  failureCode: string | null
  failureDetail: string | null
}
