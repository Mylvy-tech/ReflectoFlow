import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  addAvailability,
  listMyAvailabilities,
  listSubcontractorAvailabilities,
  removeAvailability,
} from '../subcontractorAvailabilityService'

const API = 'http://localhost:8080'
const slot = { id: 4, startsAt: '2099-01-15T14:00:00Z', endsAt: '2099-01-15T16:00:00Z' }
const upcoming = { timeZone: 'America/Toronto', availabilities: [slot] }

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('subcontractorAvailabilityService', () => {
  it('lists the signed-in Subcontractor availability and the one the Owner opens', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockImplementation(async () => Response.json(upcoming))
    vi.stubGlobal('fetch', fetchMock)

    await expect(listMyAvailabilities('sub-token', 'fr')).resolves.toEqual(upcoming)
    await expect(listSubcontractorAvailabilities(7, 'owner-token', 'fr')).resolves.toEqual(upcoming)
    expect(fetchMock.mock.calls.map((call) => call[0])).toEqual([
      `${API}/api/subcontractors/me/availabilities`,
      `${API}/api/subcontractors/7/availabilities`,
    ])
    expect(fetchMock.mock.calls[1]?.[1]?.headers).toMatchObject({ Authorization: 'Bearer owner-token' })
  })

  it('sends the date and times of a new slot and reports the field errors of the API', async () => {
    const draft = { date: '2099-01-15', startTime: '09:00', endTime: '11:00' }
    const errors = [{ field: 'endTime', message: 'Choose an end time after the start time.' }]
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(Response.json(slot, { status: 201 }))
      .mockResolvedValueOnce(Response.json({ errors }, { status: 400 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(addAvailability(draft, 'sub-token', 'en')).resolves.toEqual(slot)
    const [, options] = fetchMock.mock.calls[0] ?? []
    expect(options?.method).toBe('POST')
    expect(JSON.parse(String(options?.body))).toEqual(draft)
    await expect(addAvailability(draft, 'sub-token', 'en')).rejects.toMatchObject({
      kind: 'validation',
      fieldErrors: errors,
    })
  })

  it('removes one slot and accepts the empty answer', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(removeAvailability(4, 'sub-token', 'en')).resolves.toBeUndefined()
    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe(`${API}/api/subcontractors/me/availabilities/4`)
    expect(options?.method).toBe('DELETE')
  })
})
