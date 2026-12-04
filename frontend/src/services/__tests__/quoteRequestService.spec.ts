import { afterEach, describe, expect, it, vi } from 'vitest'

import type { QuoteRequestPayload } from '@/types/quoteRequest.ts'
import { ApiError, createQuoteRequest } from '../quoteRequestService'

const payload: QuoteRequestPayload = {
  name: 'Marie Tremblay',
  email: 'marie@example.com',
  phone: '5145551234',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  projectType: 'RESIDENTIAL',
  requestedWindowCount: 6,
}

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

// Runs the call and returns the error it throws
async function errorOf(call: Promise<unknown>): Promise<ApiError> {
  try {
    await call
  } catch (error) {
    return error as ApiError
  }
  throw new Error('The call should have failed')
}

describe('createQuoteRequest', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sends the payload with the language and returns the saved request', async () => {
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockResolvedValue(jsonResponse(201, { quoteRequestId: 'abc-123', status: 'SUBMITTED' }))
    vi.stubGlobal('fetch', fetchMock)

    const result = await createQuoteRequest(payload, 'en')

    expect(result.quoteRequestId).toBe('abc-123')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [url, options] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('http://localhost:8080/api/quote-requests')
    expect(options.method).toBe('POST')
    expect(options.headers).toEqual({
      'Content-Type': 'application/json',
      'Accept-Language': 'en',
    })
    expect(JSON.parse(options.body as string)).toEqual(payload)
  })

  it('throws a validation error with the list of invalid fields on a 400', async () => {
    const errors = [{ field: 'email', message: 'Courriel invalide' }]
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(400, { errors })))

    const error = await errorOf(createQuoteRequest(payload, 'fr'))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.kind).toBe('validation')
    expect(error.fieldErrors).toEqual(errors)
  })

  it('throws a validation error with no field when the 400 has no list', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('not json', { status: 400 })))

    const error = await errorOf(createQuoteRequest(payload, 'fr'))

    expect(error.kind).toBe('validation')
    expect(error.fieldErrors).toEqual([])
  })

  it('throws a server error on a 500', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(500, { status: 500 })))

    const error = await errorOf(createQuoteRequest(payload, 'fr'))

    expect(error.kind).toBe('server')
  })

  it('throws a network error when the server cannot be reached', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const error = await errorOf(createQuoteRequest(payload, 'fr'))

    expect(error.kind).toBe('network')
  })
})
