import { getJson } from '@/services/api'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'

const newQuoteRequestsPath = '/api/owner/quote-requests/new'

export function getNewQuoteRequests(token: string, language: string): Promise<NewQuoteRequest[]> {
  return getJson<NewQuoteRequest[]>(newQuoteRequestsPath, language, token)
}
