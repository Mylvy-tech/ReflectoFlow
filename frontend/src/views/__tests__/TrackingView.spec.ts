import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

import TrackingView from '../TrackingView.vue'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { ApiError } from '@/services/quoteRequestService'
import { getTrackedRequest } from '@/services/trackingService'

// The API is replaced: each test chooses what it answers
vi.mock('@/services/trackingService', () => ({ getTrackedRequest: vi.fn<typeof getTrackedRequest>() }))
const getTrackedRequestMock = vi.mocked(getTrackedRequest)

const REQUEST = {
  quoteRequestId: 'abc-123',
  requestedAt: '2026-12-04T15:00:00Z',
  status: 'SUBMITTED',
  projectType: 'OFFICE',
}

async function mountPage(language: 'fr' | 'en' = 'en') {
  const i18n = createI18n({ legacy: false, locale: language, messages: { fr, en } })
  const wrapper = mount(TrackingView, { props: { token: 'my-token' }, global: { plugins: [i18n] } })
  await flushPromises() // wait for the API answer
  return wrapper
}

describe('TrackingView', () => {
  it('shows the sent quote and expiry without subcontractor controls', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, status: 'QUOTED' })
    const fetchQuote = vi.fn<typeof fetch>().mockResolvedValue(Response.json({
      details: { quoteId: 42, status: 'SENT', labourHours: 1, hourlyRate: 40, labourAmount: 40,
        materialAmount: 60, subtotal: 100, gstAmount: 5, qstAmount: 9.98, totalAmount: 114.98 },
      lines: [{ filmType: 'Solar', areaSqm: 2, pricePerSqm: 30, lineTotal: 60 }],
      expiresAt: '2099-05-01T12:00:00Z',
    }))
    vi.stubGlobal('fetch', fetchQuote)
    try {
      const wrapper = await mountPage()
      expect(fetchQuote).toHaveBeenCalledWith(expect.stringContaining('/api/tracking/my-token/quote'),
        expect.objectContaining({ method: 'GET' }))
      expect(wrapper.text()).toContain('Solar')
      expect(wrapper.text()).toContain('114.98')
      expect(wrapper.text()).toContain('2099')
      expect(wrapper.find('button').exists()).toBe(false)
    } finally {
      vi.unstubAllGlobals()
    }
  })
  beforeEach(() => {
    getTrackedRequestMock.mockReset()
  })

  // AC 2. Fails if the page does not ask for its own token, or does not show the request
  it('shows the reference, date, project type and status of the request', async () => {
    getTrackedRequestMock.mockResolvedValue(REQUEST)

    const wrapper = await mountPage('en')

    expect(getTrackedRequestMock).toHaveBeenCalledWith('my-token', 'en')
    expect(wrapper.find('[data-test="tracking-reference"]').text()).toBe('abc-123')
    expect(wrapper.find('[data-test="tracking-date"]').text()).toBe('December 4, 2026')
    expect(wrapper.find('[data-test="tracking-project-type"]').text()).toBe('Office')
    expect(wrapper.find('[data-test="tracking-status"]').text()).toBe('Received')
  })

  // Fails if a text is missing in French (the page would show a key like "tracking.statuses.SUBMITTED")
  it('shows the request in French', async () => {
    getTrackedRequestMock.mockResolvedValue(REQUEST)

    const wrapper = await mountPage('fr')

    expect(wrapper.find('h1').text()).toBe('Votre demande de soumission')
    expect(wrapper.find('[data-test="tracking-status"]').text()).toBe('Reçue')
    expect(wrapper.find('[data-test="tracking-date"]').text()).toBe('4 décembre 2026')
  })

  it.each([
    ['fr', 'Évaluation planifiée'],
    ['en', 'Site evaluation scheduled'],
  ] as const)('shows that a site evaluation is scheduled (%s)', async (language, status) => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, status: 'EVALUATION_SCHEDULED' })

    const wrapper = await mountPage(language)

    expect(wrapper.find('[data-test="tracking-status"]').text()).toBe(status)
  })

  // AC 3. Fails if an expired link shows another message, or no way to get a new link
  it('shows the expired page with the company contact', async () => {
    getTrackedRequestMock.mockRejectedValue(new ApiError('expired'))

    const wrapper = await mountPage()

    expect(wrapper.find('h1').text()).toBe('This link has expired')
    expect(wrapper.find('[data-test="tracking-contact"]').text()).toContain('514-621-0031')
    expect(wrapper.find('[data-test="tracking-reference"]').exists()).toBe(false)
  })

  // AC 4. Fails if an unknown link shows another message, or no way to get a new link
  it('shows the invalid-link page with the company contact', async () => {
    getTrackedRequestMock.mockRejectedValue(new ApiError('invalid'))

    const wrapper = await mountPage()

    expect(wrapper.find('h1').text()).toBe('This link is not valid')
    expect(wrapper.find('[data-test="tracking-contact"]').text()).toContain('RS.partners@hotmail.com')
  })

  // Fails if a server problem is shown as a bad link (the Visitor would ask for a new link for nothing)
  it('shows a general error, without the new-link contact, when the server fails', async () => {
    getTrackedRequestMock.mockRejectedValue(new ApiError('server'))

    const wrapper = await mountPage()

    expect(wrapper.find('h1').text()).toBe('Your request could not be loaded')
    expect(wrapper.find('[data-test="tracking-contact"]').exists()).toBe(false)
  })
})
