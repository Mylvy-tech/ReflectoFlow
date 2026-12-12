import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { getNewQuoteRequests } from '@/services/ownerQuoteRequestService'
import NewQuoteRequestsView from '../NewQuoteRequestsView.vue'

vi.mock('@/services/ownerQuoteRequestService', () => ({
  getNewQuoteRequests: vi.fn<typeof getNewQuoteRequests>(),
}))

const owner: Account = { role: 'OWNER', name: 'Leslie N.' }

describe('NewQuoteRequestsView', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows the Owner heading and the list of new requests', async () => {
    i18n.global.locale.value = 'fr'
    vi.mocked(getNewQuoteRequests).mockResolvedValue([])

    const wrapper = mount(NewQuoteRequestsView, {
      global: {
        plugins: [i18n],
        stubs: { RouterLink: RouterLinkStub },
        provide: {
          [accountSessionKey as symbol]: {
            account: shallowRef(owner),
            getToken: async () => 'owner-token',
            signOut: async () => {},
          },
        },
      },
    })
    await flushPromises()

    expect(wrapper.find('.owner-page-heading p').text()).toBe('Espace propriétaire')
    expect(wrapper.find('h1').text()).toBe('Demandes reçues')
    expect(wrapper.find('[data-test="new-requests-empty"]').exists()).toBe(true)
    expect(getNewQuoteRequests).toHaveBeenCalledExactlyOnceWith('owner-token', 'fr')
    expect(wrapper.findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'owner-scheduled-evaluations' })
  })
})
