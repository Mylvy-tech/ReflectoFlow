import { getAccessToken } from '@/auth/accessToken'
import { API_ERROR_KIND, API_URL, ApiError, HTTP_STATUS } from '@/services/apiClient'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'

const NEW_QUOTE_REQUESTS_PATH = '/api/owner/quote-requests/new'

export async function getNewQuoteRequests(): Promise<NewQuoteRequest[]> {
  const token = await getAccessToken()
  if (!token) {
    throw new ApiError(API_ERROR_KIND.unauthorized)
  }

  let response: Response
  try {
    response = await fetch(`${API_URL}${NEW_QUOTE_REQUESTS_PATH}`, {
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
    })
  } catch {
    throw new ApiError(API_ERROR_KIND.network)
  }

  if (response.ok) {
    return (await response.json()) as NewQuoteRequest[]
  }

  if (response.status === HTTP_STATUS.unauthorized || response.status === HTTP_STATUS.forbidden) {
    throw new ApiError(API_ERROR_KIND.unauthorized)
  }

  throw new ApiError(API_ERROR_KIND.server)
}
