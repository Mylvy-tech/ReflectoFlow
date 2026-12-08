import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { clearAccessTokenProvider, setAccessTokenProvider } from '@/auth/accessToken'
import { API_ERROR_KIND, ApiError, API_URL } from '@/services/apiClient'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import { getNewQuoteRequests } from '../ownerQuoteRequestService'

const TOKEN = 'owner-token'

const newest: NewQuoteRequest = {
  quoteRequestId: 'newest',
  name: 'Marie Tremblay',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  projectType: 'RESIDENTIAL',
  requestedAt: '2026-11-02T10:00:00Z',
}

const oldest: NewQuoteRequest = { ...newest, quoteRequestId: 'oldest', requestedAt: '2026-11-01T10:00:00Z' }

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

async function errorOf(call: Promise<unknown>): Promise<ApiError> {
  try {
    await call
  } catch (error) {
    return error as ApiError
  }
  throw new Error('The call should have failed')
}

describe('getNewQuoteRequests', () => {
  beforeEach(() => {
    setAccessTokenProvider(async () => TOKEN)
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    clearAccessTokenProvider()
  })

  it('sends the token and returns the requests in the order of the API', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(200, [newest, oldest]))
    vi.stubGlobal('fetch', fetchMock)

    const requests = await getNewQuoteRequests()

    expect(requests.map((request) => request.quoteRequestId)).toEqual(['newest', 'oldest'])
    expect(fetchMock).toHaveBeenCalledOnce()
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API_URL}/api/owner/quote-requests/new`)
    expect(options?.headers).toMatchObject({ Authorization: `Bearer ${TOKEN}` })
  })

  it('returns an empty list when there is no new request', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(200, [])))

    expect(await getNewQuoteRequests()).toEqual([])
  })

  it('does not call the API when nobody is signed in', async () => {
    clearAccessTokenProvider()
    const fetchMock = vi.fn<typeof fetch>()
    vi.stubGlobal('fetch', fetchMock)

    const error = await errorOf(getNewQuoteRequests())

    expect(error.kind).toBe(API_ERROR_KIND.unauthorized)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it.each([401, 403])('turns a %i into an unauthorized error', async (status) => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(status, {})))

    const error = await errorOf(getNewQuoteRequests())

    expect(error).toBeInstanceOf(ApiError)
    expect(error.kind).toBe(API_ERROR_KIND.unauthorized)
  })

  it('turns any other failed status into a server error', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(500, {})))

    const error = await errorOf(getNewQuoteRequests())

    expect(error.kind).toBe(API_ERROR_KIND.server)
  })

  it('turns an unreachable server into a network error', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const error = await errorOf(getNewQuoteRequests())

    expect(error.kind).toBe(API_ERROR_KIND.network)
  })
})
