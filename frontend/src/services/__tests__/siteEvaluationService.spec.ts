import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/services/api'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import type { AssignedSiteEvaluation } from '@/types/siteEvaluation'
import {
  assignSiteEvaluation,
  changeSiteEvaluation,
  getNewQuoteRequest,
  getScheduledSiteEvaluation,
  listAssignableSubcontractors,
  listScheduledSiteEvaluations,
} from '../siteEvaluationService'

const API = 'http://localhost:8080'

const request: NewQuoteRequest = {
  quoteRequestId: 'request-1',
  name: 'Marie Tremblay',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  projectType: 'RESIDENTIAL',
  requestedAt: '2026-11-02T10:00:00Z',
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('getNewQuoteRequest', () => {
  it('loads one new request with the Owner token', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(request))
    vi.stubGlobal('fetch', fetchMock)

    await expect(getNewQuoteRequest('request-1', 'owner-token', 'fr')).resolves.toEqual(request)
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/owner/quote-requests/new/request-1`)
    expect(options?.headers).toMatchObject({ Authorization: 'Bearer owner-token', 'Accept-Language': 'fr' })
  })

  it('reports a request that is no longer new as not found', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({}, { status: 404 })))

    await expect(getNewQuoteRequest('request-1', 'owner-token', 'fr')).rejects.toMatchObject({ kind: 'not-found' })
  })
})

describe('listAssignableSubcontractors', () => {
  it('loads the active Subcontractors', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json([{ id: 7, fullName: 'Camille Martin' }]))
    vi.stubGlobal('fetch', fetchMock)

    await expect(listAssignableSubcontractors('owner-token', 'en')).resolves.toEqual([
      { id: 7, fullName: 'Camille Martin' },
    ])
    expect(fetchMock.mock.calls[0]?.[0]).toBe(`${API}/api/owner/subcontractors`)
  })
})

describe('assignSiteEvaluation', () => {
  const assignment = { subcontractorId: 7, startsAt: '2026-12-09T14:00:00.000Z' }

  it('sends the Subcontractor and the date for the request', async () => {
    const saved: AssignedSiteEvaluation = {
      quoteRequestId: 'request-1',
      quoteRequestStatus: 'EVALUATION_SCHEDULED',
      subcontractorId: 7,
      subcontractorName: 'Camille Martin',
      startsAt: assignment.startsAt,
      endsAt: '2026-12-09T16:00:00.000Z',
    }
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(saved, { status: 201 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(assignSiteEvaluation('request-1', assignment, 'owner-token', 'fr')).resolves.toEqual(saved)
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/owner/quote-requests/request-1/site-evaluation`)
    expect(options?.method).toBe('POST')
    expect(options?.body).toBe(JSON.stringify(assignment))
  })

  it('returns the field and code when the Subcontractor is already booked', async () => {
    const conflict = {
      errors: [{ field: 'subcontractorId', message: 'Booked', code: 'siteEvaluation.subcontractor.unavailable' }],
    }
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json(conflict, { status: 409 })))

    const error = await assignSiteEvaluation('request-1', assignment, 'owner-token', 'fr').catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({
      kind: 'validation',
      fieldErrors: [{ field: 'subcontractorId', code: 'siteEvaluation.subcontractor.unavailable' }],
    })
  })
})

describe('scheduled site evaluations', () => {
  const scheduled = {
    id: 5,
    quoteRequestId: 'request-1',
    clientName: 'Marie Tremblay',
    street: '123 Rue Principale',
    city: 'Chambly',
    province: 'QC',
    postalCode: 'J3L 1A1',
    subcontractorId: 7,
    subcontractorName: 'Camille Martin',
    startsAt: '2099-01-15T14:00:00Z',
    endsAt: '2099-01-15T16:00:00Z',
  }

  it('lists the scheduled evaluations and loads one of them', async () => {
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(Response.json([scheduled]))
      .mockResolvedValueOnce(Response.json(scheduled))
    vi.stubGlobal('fetch', fetchMock)

    await expect(listScheduledSiteEvaluations('owner-token', 'fr')).resolves.toEqual([scheduled])
    await expect(getScheduledSiteEvaluation(5, 'owner-token', 'fr')).resolves.toEqual(scheduled)
    expect(fetchMock.mock.calls.map((call) => call[0])).toEqual([
      `${API}/api/owner/site-evaluations`,
      `${API}/api/owner/site-evaluations/5`,
    ])
  })

  it('sends the change with PUT', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json({ subcontractorId: 8 }))
    vi.stubGlobal('fetch', fetchMock)
    const assignment = { subcontractorId: 8, startsAt: '2099-01-16T14:00:00.000Z' }

    await changeSiteEvaluation(5, assignment, 'owner-token', 'en')

    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/owner/site-evaluations/5`)
    expect(options?.method).toBe('PUT')
    expect(options?.body).toBe(JSON.stringify(assignment))
    expect(options?.headers).toMatchObject({ 'Content-Type': 'application/json', Authorization: 'Bearer owner-token' })
  })

})
