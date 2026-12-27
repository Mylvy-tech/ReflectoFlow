import { getJson } from '@/services/api'
import type { ClientRequest } from '@/types/clientRequest'

// US-11: the requests sent from the signed-in Client's verified email, newest first
export function getMyRequests(token: string, language: string): Promise<ClientRequest[]> {
  return getJson<ClientRequest[]>('/api/client/requests', language, token)
}
