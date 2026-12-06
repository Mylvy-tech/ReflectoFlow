import type { QuoteRequestPayload, QuoteRequestResponse } from '@/types/quoteRequest'
import { postJson } from '@/services/api'

export { ApiError } from '@/services/api'

export function createQuoteRequest(
  payload: QuoteRequestPayload,
  language: string,
): Promise<QuoteRequestResponse> {
  return postJson<QuoteRequestResponse>('/api/quote-requests', payload, language)
}
