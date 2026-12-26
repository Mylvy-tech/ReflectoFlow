import type { TrackedQuoteLine } from '@/types/tracking'

// US-18: a signed-in Client's own quote (GET /api/client/quotes/{quoteId}). Amounts are in Canadian dollars.
export interface ClientQuote {
  quoteId: number
  status: 'SENT' | 'ACCEPTED' | 'EXPIRED'
  lines: TrackedQuoteLine[]
  labourAmount: number
  subtotal: number
  gstAmount: number
  qstAmount: number
  totalAmount: number
  sentAt: string
  expiresAt: string
  // When the Client approved it, null before
  respondedAt: string | null
  installationScheduled: boolean
}
