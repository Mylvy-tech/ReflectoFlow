import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import { getNewQuoteRequests } from '@/services/ownerQuoteRequestService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import NewQuoteRequestList from '../NewQuoteRequestList.vue'

vi.mock('@/services/ownerQuoteRequestService', () => ({
  getNewQuoteRequests: vi.fn<typeof getNewQuoteRequests>(),
}))

const getNewQuoteRequestsMock = vi.mocked(getNewQuoteRequests)

const newest: NewQuoteRequest = {
  quoteRequestId: 'newest',
  name: 'Marie Tremblay',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  projectType: 'RESIDENTIAL',
  requestedAt: '2026-11-02T15:30:00Z',
}

const oldest: NewQuoteRequest = {
  ...newest,
  quoteRequestId: 'oldest',
  name: 'Jean Gagnon',
  projectType: 'COMMERCIAL',
  requestedAt: '2026-11-01T10:00:00Z',
}

const owner: Account = { role: 'OWNER', name: 'Leslie N.' }

function mountWithSession(token: string | null = 'owner-token') {
  return mount(NewQuoteRequestList, {
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: {
          account: shallowRef(owner),
          getToken: async () => token,
          signOut: async () => {},
        },
      },
    },
  })
}

async function mountList(token: string | null = 'owner-token') {
  const wrapper = mountWithSession(token)
  await flushPromises()
  return wrapper
}

describe('NewQuoteRequestList', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows each request in the order of the API, with name, address, project type and date', async () => {
    getNewQuoteRequestsMock.mockResolvedValue([newest, oldest])

    const wrapper = await mountList()
    const rows = wrapper.findAll('[data-test="new-request-row"]')

    expect(rows).toHaveLength(2)
    expect(rows[0]?.text()).toContain('Marie Tremblay')
    expect(rows[0]?.text()).toContain('Résidentiel')
    expect(rows[0]?.find('[data-test="new-request-address"]').text()).toBe(
      '123 Rue Principale, Chambly, QC J3L 1A1',
    )
    const date = rows[0]?.find('[data-test="new-request-date"]')
    expect(date?.attributes('datetime')).toBe(newest.requestedAt)
    expect(date?.text()).toContain('2026')
    expect(rows[0]?.findComponent(RouterLinkStub).props('to')).toEqual({
      name: 'owner-assign-site-evaluation',
      params: { quoteRequestId: 'newest' },
    })
    expect(rows[0]?.find('[data-test="new-request-assign"]').text()).toBe('Assigner une évaluation')
    expect(rows[1]?.text()).toContain('Jean Gagnon')
    expect(rows[1]?.text()).toContain('Commercial')
    expect(getNewQuoteRequestsMock).toHaveBeenCalledWith('owner-token', 'fr')
  })

  it('writes the texts in the current language', async () => {
    i18n.global.locale.value = 'en'
    getNewQuoteRequestsMock.mockResolvedValue([newest])

    const wrapper = await mountList()

    expect(wrapper.find('h2').text()).toBe('New requests')
    expect(wrapper.find('[data-test="new-request-row"]').text()).toContain('Residential · New · To review')
  })

  it('says there are no new requests when the list is empty', async () => {
    getNewQuoteRequestsMock.mockResolvedValue([])

    const wrapper = await mountList()

    expect(wrapper.find('[data-test="new-requests-empty"]').text()).toContain('Aucune nouvelle demande')
    expect(wrapper.find('[data-test="new-request-row"]').exists()).toBe(false)
  })

  it('shows the loading notice until the requests arrive', async () => {
    getNewQuoteRequestsMock.mockReturnValue(new Promise(() => {}))

    const wrapper = mountWithSession()

    expect(wrapper.find('[data-test="new-requests-loading"]').exists()).toBe(true)
    expect(wrapper.find('section').attributes('aria-busy')).toBe('true')
  })

  it('shows an error that can be retried, then the requests', async () => {
    getNewQuoteRequestsMock
      .mockRejectedValueOnce(new ApiError('server'))
      .mockResolvedValueOnce([newest])

    const wrapper = await mountList()
    expect(wrapper.find('[data-test="new-requests-error"]').attributes('role')).toBe('alert')

    await wrapper.find('[data-test="new-requests-retry"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-test="new-requests-error"]').exists()).toBe(false)
    expect(wrapper.findAll('[data-test="new-request-row"]')).toHaveLength(1)
  })

  it('shows the server error when an unexpected error happens', async () => {
    getNewQuoteRequestsMock.mockRejectedValue(new Error('unexpected'))

    const wrapper = await mountList()

    expect(wrapper.find('[data-test="new-requests-error"]').text()).toContain(
      "Les demandes n'ont pas pu être chargées",
    )
    expect(wrapper.find('[data-test="new-requests-retry"]').exists()).toBe(true)
  })

  it('asks to sign in as the Owner, without a retry button, when access is refused', async () => {
    getNewQuoteRequestsMock.mockRejectedValue(new ApiError('permission'))

    const wrapper = await mountList()

    expect(wrapper.find('[data-test="new-requests-error"]').text()).toContain('compte propriétaire')
    expect(wrapper.find('[data-test="new-requests-retry"]').exists()).toBe(false)
  })

  it('does not call the API when nobody is signed in', async () => {
    const wrapper = await mountList(null)

    expect(wrapper.find('[data-test="new-requests-error"]').text()).toContain('compte propriétaire')
    expect(getNewQuoteRequestsMock).not.toHaveBeenCalled()
  })
})
