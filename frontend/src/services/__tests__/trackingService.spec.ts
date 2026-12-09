import { afterEach, describe, expect, it, vi } from 'vitest'

import { ApiError } from '../quoteRequestService'
import { getTrackedRequest } from '../trackingService'

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

// Runs the call and returns the kind of the ApiError it throws
async function errorKindOf(call: Promise<unknown>): Promise<string> {
  try {
    await call
  } catch (error) {
    return (error as ApiError).kind
  }
  throw new Error('The call should have failed')
}

describe('getTrackedRequest', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  // Fails if the token is not in the path, or the language is not sent
  it('calls the tracking endpoint with the token and returns the request', async () => {
    const request = { quoteRequestId: 'abc-123', requestedAt: '2026-12-04T15:00:00Z', status: 'SUBMITTED', projectType: 'OFFICE' }
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(200, request))
    vi.stubGlobal('fetch', fetchMock)

    const result = await getTrackedRequest('my_token-123', 'en')

    expect(result).toEqual(request)
    const [url, options] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('http://localhost:8080/api/tracking/my_token-123')
    expect(options.headers).toEqual({ 'Accept-Language': 'en' })
  })

  // Fails if the page could not tell an unknown link (AC 4) from an expired one (AC 3)
  it('turns 404 into "invalid" and 410 into "expired"', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(404, {})))
    expect(await errorKindOf(getTrackedRequest('t', 'fr'))).toBe('invalid')

    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(410, {})))
    expect(await errorKindOf(getTrackedRequest('t', 'fr'))).toBe('expired')
  })

  // Fails if a server or network problem is shown as "invalid link" (the Visitor would think the link is wrong)
  it('turns other answers into "server" and a failed call into "network"', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(500, {})))
    expect(await errorKindOf(getTrackedRequest('t', 'fr'))).toBe('server')

    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockRejectedValue(new TypeError('Failed to fetch')))
    expect(await errorKindOf(getTrackedRequest('t', 'fr'))).toBe('network')
  })
})
