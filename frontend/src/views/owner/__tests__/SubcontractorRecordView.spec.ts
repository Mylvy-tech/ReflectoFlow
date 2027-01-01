import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { ref, shallowRef } from 'vue'
import { createI18n } from 'vue-i18n'

import SubcontractorRecordView from '../SubcontractorRecordView.vue'
import { subcontractorConfirmationKey } from '../subcontractorConfirmation'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import { ApiError } from '@/services/api'
import { listSubcontractorAvailabilities } from '@/services/subcontractorAvailabilityService'
import { formatAvailabilityDay } from '@/utils/formatAvailability'
import { installationWindow } from '@/utils/formatInstallationTime'
import { getSubcontractor, retrySubcontractorInvitation } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'

// The API is replaced: each test chooses what it answers
vi.mock('@/services/subcontractorService', () => ({
  getSubcontractor: vi.fn<typeof getSubcontractor>(),
  retrySubcontractorInvitation: vi.fn<typeof retrySubcontractorInvitation>(),
}))
vi.mock('@/services/subcontractorAvailabilityService', () => ({
  listSubcontractorAvailabilities: vi.fn<typeof listSubcontractorAvailabilities>(),
}))
const getMock = vi.mocked(getSubcontractor)
const availabilityMock = vi.mocked(listSubcontractorAvailabilities)
const retryMock = vi.mocked(retrySubcontractorInvitation)

const SAVED: SavedSubcontractor = {
  id: 12,
  fullName: 'Jean Roy',
  email: 'jean@example.com',
  phone: '5145551234',
  status: 'ACTIVE',
  invitationStatus: 'FAILED',
  accountLinked: false,
}

// The signed-in Owner: getToken gives the token sent to the API
function ownerSession(token: string | null = 'owner-token'): AccountSession {
  return { account: ref(null), getToken: async () => token, signOut: async () => {} }
}

async function mountPage(options: { justAdded?: SavedSubcontractor; token?: string | null } = {}) {
  const i18n = createI18n({ legacy: false, locale: 'en', messages: { fr, en } })
  const wrapper = mount(SubcontractorRecordView, {
    props: { id: 12 },
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: ownerSession(options.token),
        [subcontractorConfirmationKey as symbol]: shallowRef(options.justAdded ?? null),
      },
    },
  })
  await flushPromises() // wait for the API answer
  return wrapper
}

function alertText(wrapper: Awaited<ReturnType<typeof mountPage>>) {
  return wrapper.get('[role="alert"]').text()
}

describe('SubcontractorRecordView', () => {
  beforeEach(() => {
    getMock.mockReset()
    retryMock.mockReset()
    availabilityMock.mockReset()
    availabilityMock.mockResolvedValue({ timeZone: 'America/Toronto', availabilities: [] })
  })

  // Fails if the page does not load the record with the Owner's token, or does not show it
  it('loads the record with the Owner token and shows the contact', async () => {
    getMock.mockResolvedValue(SAVED)

    const wrapper = await mountPage()

    expect(getMock).toHaveBeenCalledWith(12, 'owner-token', 'en')
    expect(wrapper.get('h1').text()).toBe('Subcontractor added')
    expect(wrapper.text()).toContain('Jean Roy')
    expect(wrapper.text()).toContain('514 555-1234')
  })

  // Fails if the page calls the API again for the record it just saved
  it('uses the record that was just added without calling the API', async () => {
    const wrapper = await mountPage({ justAdded: SAVED })

    expect(getMock).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('Jean Roy')
  })

  // Fails if an error is shown with the wrong message, or with no way back
  it.each([
    ['not-found', en.owner.add.recordUnavailable],
    ['permission', en.owner.add.recordPermissionDenied],
    ['server', en.owner.add.recordLoadError],
  ] as const)('shows the right message when loading fails with "%s"', async (kind, message) => {
    getMock.mockRejectedValue(new ApiError(kind))

    const wrapper = await mountPage()

    expect(alertText(wrapper)).toBe(message)
    expect(wrapper.getComponent(RouterLinkStub).props('to')).toEqual({ name: 'owner-dashboard' })
  })

  // Fails if the API is called without a token
  it('does not call the API when there is no signed-in session token', async () => {
    const wrapper = await mountPage({ token: null })

    expect(getMock).not.toHaveBeenCalled()
    expect(alertText(wrapper)).toBe(en.owner.add.recordPermissionDenied)
  })

  // Fails if the retry button does not resend the invitation or does not show the new status
  it('retries the invitation and shows that it was sent', async () => {
    retryMock.mockResolvedValue({ ...SAVED, invitationStatus: 'SENT' })
    const wrapper = await mountPage({ justAdded: SAVED })

    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(retryMock).toHaveBeenCalledWith(12, 'owner-token', 'en')
    expect(wrapper.text()).toContain(en.owner.add.invitationSent)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  // Fails if a failed retry is not reported to the Owner
  it.each([
    ['the email still fails', () => retryMock.mockResolvedValue(SAVED)],
    ['the server fails', () => retryMock.mockRejectedValue(new ApiError('server'))],
  ])('shows the retry error when %s', async (_case, answer) => {
    answer()
    const wrapper = await mountPage({ justAdded: SAVED })

    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(alertText(wrapper)).toBe(en.owner.add.retryError)
    expect(wrapper.text()).toContain('Jean Roy') // the record stays on the page
  })

  // Fails if the record stays visible after the API says the Owner no longer has access
  it('hides the record when the retry is refused', async () => {
    retryMock.mockRejectedValue(new ApiError('permission'))
    const wrapper = await mountPage({ justAdded: SAVED })

    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(alertText(wrapper)).toBe(en.owner.add.recordPermissionDenied)
    expect(wrapper.text()).not.toContain('Jean Roy')
  })

  it('shows the availability of the Subcontractor read-only in the business time zone', async () => {
    availabilityMock.mockResolvedValue({
      timeZone: 'Asia/Tokyo',
      availabilities: [{ id: 4, startsAt: '2099-01-15T14:00:00Z', endsAt: '2099-01-15T16:00:00Z' }],
    })

    const wrapper = await mountPage({ justAdded: SAVED })

    expect(availabilityMock).toHaveBeenCalledWith(12, 'owner-token', 'en')
    const items = wrapper.findAll('[data-test="availability-item"]')
    expect(items).toHaveLength(1)
    expect(items[0]?.get('time').attributes('datetime')).toBe('2099-01-15T14:00:00Z')
    expect(items[0]?.text()).toContain(formatAvailabilityDay('2099-01-15T14:00:00Z', 'en', 'Asia/Tokyo'))
    expect(items[0]?.text()).toContain(installationWindow('2099-01-15T14:00:00Z', '2099-01-15T16:00:00Z', 'en', 'Asia/Tokyo'))
    expect(items[0]?.find('button').exists()).toBe(false)
  })

  it('says when the Subcontractor has no availability', async () => {
    const wrapper = await mountPage({ justAdded: SAVED })

    expect(wrapper.get('[data-test="record-availability-empty"]').text()).toBe(en.availability.owner.empty)
  })
})
