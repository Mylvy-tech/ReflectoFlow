import { afterEach, describe, expect, it, vi } from 'vitest'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import { getNewQuoteRequests } from '../ownerQuoteRequestService'

const API = 'http://localhost:8080'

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

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('getNewQuoteRequests', () => {
  it('sends the Owner token and returns the requests in the order of the API', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json([newest, oldest]))
    vi.stubGlobal('fetch', fetchMock)

    const requests = await getNewQuoteRequests('owner-token', 'fr')

    expect(requests.map((request) => request.quoteRequestId)).toEqual(['newest', 'oldest'])
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/owner/quote-requests/new`)
    expect(options?.headers).toMatchObject({ Authorization: 'Bearer owner-token', 'Accept-Language': 'fr' })
  })

  it.each([401, 403])('turns a %i into a permission error', async (status) => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({}, { status })))

    await expect(getNewQuoteRequests('owner-token', 'fr')).rejects.toMatchObject({ kind: 'permission' })
  })

  it('turns an unreachable server into a network error', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(getNewQuoteRequests('owner-token', 'fr')).rejects.toMatchObject({ kind: 'network' })
  })
})
