import { afterEach, describe, expect, it, vi } from 'vitest'
import type { SavedSubcontractor, SubcontractorContact } from '@/types/subcontractor'
import {
  createSubcontractor,
  getSubcontractor,
  retrySubcontractorInvitation,
} from '../subcontractorService'

const contact: SubcontractorContact = {
  fullName: 'Camille Martin',
  email: 'camille@example.com',
  phone: '5145550100',
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('createSubcontractor', () => {
  it('sends the contact details with the Owner token and language', async () => {
    const saved: SavedSubcontractor = {
      ...contact,
      id: 42,
      status: 'ACTIVE',
      invitationStatus: 'SENT',
      accountLinked: false,
    }
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(saved, { status: 201 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(createSubcontractor(contact, 'owner-token', 'fr')).resolves.toEqual(saved)
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith('http://localhost:8080/api/subcontractors', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept-Language': 'fr',
        Authorization: 'Bearer owner-token',
      },
      body: JSON.stringify(contact),
    })
  })

  it('reports a permission error when the API rejects the Owner token', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 403 })))

    await expect(createSubcontractor(contact, 'owner-token', 'en')).rejects.toMatchObject({
      kind: 'permission',
    })
  })

  it('reports a duplicate email conflict as a field error', async () => {
    const errors = [{
      field: 'email',
      code: 'subcontractor.email.duplicate',
      message: 'This email is already in use or invited.',
    }]
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json({ errors }, { status: 409 })))

    await expect(createSubcontractor(contact, 'owner-token', 'en')).rejects.toMatchObject({
      kind: 'validation',
      fieldErrors: errors,
    })
  })

  it('uses the general error when the conflict contains no valid field errors', async () => {
    const response = Response.json({ errors: [null] }, { status: 409 })
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response))

    await expect(createSubcontractor(contact, 'owner-token', 'en')).rejects.toMatchObject({
      kind: 'server',
      fieldErrors: [],
    })
  })
})

describe('saved invitations', () => {
  const failed: SavedSubcontractor = {
    ...contact, id: 42, status: 'ACTIVE', invitationStatus: 'FAILED', accountLinked: false,
  }
  const headers = { 'Accept-Language': 'fr', Authorization: 'Bearer owner-token' }

  it('retries an invitation on the existing record', async () => {
    const sent: SavedSubcontractor = { ...failed, invitationStatus: 'SENT' }
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(sent))
    vi.stubGlobal('fetch', fetchMock)

    await expect(retrySubcontractorInvitation(42, 'owner-token', 'fr')).resolves.toEqual(sent)
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      'http://localhost:8080/api/subcontractors/42/invitation/retry',
      { method: 'POST', headers: { ...headers, 'Content-Type': 'application/json' }, body: '{}' },
    )
  })

  // Fails if the record page asks for another record, or without the Owner token
  it('loads one record by its id', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(Response.json(failed))
    vi.stubGlobal('fetch', fetchMock)

    await expect(getSubcontractor(42, 'owner-token', 'fr')).resolves.toEqual(failed)
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      'http://localhost:8080/api/subcontractors/42',
      { method: 'GET', cache: 'no-store', headers },
    )
  })

  // Fails if a deleted record is not reported as "not found" (the page shows "no longer available")
  it('reports a record that does not exist as not found', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(new Response(null, { status: 404 })))

    await expect(getSubcontractor(99, 'owner-token', 'en')).rejects.toMatchObject({ kind: 'not-found' })
  })
})
