import { getJson, postJson } from '@/services/api'
import type { ClientQuote } from '@/types/clientQuote'

// US-18: the signed-in Client's quote. Errors (ApiError):
// 'permission' (not their quote), 'not-found', 'expired' (410),
// 'server' with code 'clientQuote.notOpen' (already answered) or 'clientQuote.tryLater', 'network'.
export function getMyQuote(quoteId: number, token: string, language: string): Promise<ClientQuote> {
  return getJson<ClientQuote>(`/api/client/quotes/${quoteId}`, language, token)
}

export function approveMyQuote(quoteId: number, token: string, language: string): Promise<ClientQuote> {
  return postJson<ClientQuote>(`/api/client/quotes/${quoteId}/approval`, {}, language, token)
}
