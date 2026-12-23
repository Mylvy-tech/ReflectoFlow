// What GET /api/tracking/{token} returns. Only public data: no name, email, phone or address.
export interface TrackedRequest {
  quoteRequestId: string
  requestedAt: string
  status: string
  projectType: string
  // US-28 AC 1: the current step and when it last changed
  step: TrackingStep
  lastChangedAt: string
  // US-28 AC 2: null until the Owner schedules the site evaluation
  evaluationStartsAt: string | null
  evaluationEndsAt: string | null
  // US-28 AC 3: null until the quote is sent (a draft never reaches the browser, AC 4)
  quote: TrackedQuote | null
}

// In the order the Visitor goes through them (CANCELLED is shown on its own)
export const trackingSteps = ['RECEIVED', 'EVALUATION_SCHEDULED', 'QUOTE_IN_PREPARATION', 'QUOTE_SENT'] as const
export type TrackingStep = (typeof trackingSteps)[number] | 'CANCELLED'

// Amounts are in Canadian dollars
export interface TrackedQuote {
  lines: TrackedQuoteLine[]
  labourAmount: number
  subtotal: number
  gstAmount: number
  qstAmount: number
  totalAmount: number
  // When the quote was sent, and the last day it can be approved
  sentAt: string
  expiresAt: string
  // US-18: for the "Sign in to approve" link, and SENT, ACCEPTED or EXPIRED
  quoteId: number
  status: 'SENT' | 'ACCEPTED' | 'EXPIRED'
}

export interface TrackedQuoteLine {
  filmType: string
  areaSqm: number
  pricePerSqm: number
  lineTotal: number
}
