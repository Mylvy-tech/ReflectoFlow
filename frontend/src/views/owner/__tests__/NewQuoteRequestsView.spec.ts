import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { i18n } from '@/i18n'
import { getNewQuoteRequests } from '@/services/ownerQuoteRequestService'
import NewQuoteRequestsView from '../NewQuoteRequestsView.vue'

vi.mock('@/services/ownerQuoteRequestService', () => ({
  getNewQuoteRequests: vi.fn<typeof getNewQuoteRequests>(),
}))

vi.mock('@clerk/vue', () => ({
  useAuth: () => ({ getToken: { value: async () => 'owner-token' } }),
}))

describe('NewQuoteRequestsView', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows the owner space title and the list of new requests', async () => {
    i18n.global.locale.value = 'fr'
    vi.mocked(getNewQuoteRequests).mockResolvedValue([])

    const wrapper = mount(NewQuoteRequestsView, { global: { plugins: [i18n] } })
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Espace propriétaire')
    expect(wrapper.find('[data-test="new-requests-empty"]').exists()).toBe(true)
    expect(getNewQuoteRequests).toHaveBeenCalledExactlyOnceWith('owner-token')
  })
})
