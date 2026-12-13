import { afterEach, describe, expect, it, vi } from 'vitest'
import { dismissNotification, getAssignedSiteEvaluation, listMyNotifications, listMyWork } from '../subcontractorWorkService'

const API = 'http://localhost:8080'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('subcontractorWorkService', () => {
  it('loads the work and the notifications of the signed-in Subcontractor', async () => {
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(Response.json([{ id: 5 }]))
      .mockResolvedValueOnce(Response.json([{ id: 3 }]))
    vi.stubGlobal('fetch', fetchMock)

    await expect(listMyWork('sub-token', 'fr')).resolves.toEqual([{ id: 5 }])
    await expect(listMyNotifications('sub-token', 'fr')).resolves.toEqual([{ id: 3 }])
    expect(fetchMock.mock.calls.map((call) => call[0])).toEqual([
      `${API}/api/subcontractors/me/work`,
      `${API}/api/subcontractors/me/notifications`,
    ])
    expect(fetchMock.mock.calls[0]?.[1]?.headers).toMatchObject({ Authorization: 'Bearer sub-token' })
  })

  it('loads one assigned evaluation by its id', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json({ id: 5 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(getAssignedSiteEvaluation(5, 'sub-token', 'fr')).resolves.toEqual({ id: 5 })
    expect(fetchMock.mock.calls[0]?.[0]).toBe(`${API}/api/site-evaluations/5`)
  })

  it('dismisses a notification and accepts the empty answer', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(dismissNotification(3, 'sub-token', 'en')).resolves.toBeUndefined()
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/subcontractors/me/notifications/3/read`)
    expect(options?.method).toBe('POST')
  })

})
