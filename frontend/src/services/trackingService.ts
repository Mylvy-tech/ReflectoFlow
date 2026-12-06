import type { TrackedRequest } from '@/types/tracking'
import { ApiError } from '@/services/quoteRequestService'

const API_URL: string = import.meta.env.VITE_API_URL || 'http://localhost:8080'

// Reads the request behind a tracking token (US-27).
// Errors (ApiError.kind): 'invalid' (404, unknown token), 'expired' (410), 'network', 'server'.
export async function getTrackedRequest(token: string, language: string): Promise<TrackedRequest> {
  let response: Response
  try {
    // encodeURIComponent: whatever is in the address bar stays one piece of the path
    response = await fetch(`${API_URL}/api/tracking/${encodeURIComponent(token)}`, {
      headers: { 'Accept-Language': language },
    })
  } catch {
    throw new ApiError('network')
  }

  if (response.ok) {
    return (await response.json()) as TrackedRequest
  }
  if (response.status === 404) {
    throw new ApiError('invalid')
  }
  if (response.status === 410) {
    throw new ApiError('expired')
  }
  throw new ApiError('server')
}
