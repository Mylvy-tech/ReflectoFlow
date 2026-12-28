import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

import TrackingView from '../TrackingView.vue'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { ApiError } from '@/services/quoteRequestService'
import { getTrackedRequest } from '@/services/trackingService'
import type { TrackedQuote, TrackedRequest } from '@/types/tracking'

// The API is replaced: each test chooses what it answers
vi.mock('@/services/trackingService', () => ({ getTrackedRequest: vi.fn<typeof getTrackedRequest>() }))
const getTrackedRequestMock = vi.mocked(getTrackedRequest)

const REQUEST: TrackedRequest = {
  quoteRequestId: 'abc-123',
  requestedAt: '2026-12-04T15:00:00Z',
  status: 'SUBMITTED',
  projectType: 'OFFICE',
  step: 'RECEIVED',
  lastChangedAt: '2026-12-04T15:00:00Z',
  evaluationStartsAt: null,
  evaluationEndsAt: null,
  quote: null,
}

// 2 m² of solar film at 100 $ + 150 $ of labour, with the Quebec taxes
const SENT_QUOTE: TrackedQuote = {
  lines: [{ filmType: 'SOLAR', areaSqm: 2, pricePerSqm: 100, lineTotal: 200 }],
  labourAmount: 150,
  subtotal: 350,
  gstAmount: 17.5,
  qstAmount: 34.91,
  totalAmount: 402.41,
  sentAt: '2026-12-11T15:00:00Z',
  expiresAt: '2027-01-10T15:00:00Z',
  quoteId: 56,
  status: 'SENT',
}

async function mountPage(language: 'fr' | 'en' = 'en') {
  const i18n = createI18n({ legacy: false, locale: language, messages: { fr, en } })
  const wrapper = mount(TrackingView, {
    props: { token: 'my-token' },
    global: { plugins: [i18n], stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises() // wait for the API answer
  return wrapper
}

describe('TrackingView', () => {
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
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'EVALUATION_SCHEDULED' })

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

// US-28: the step, the appointment and the quote
describe('TrackingView progress', () => {
  beforeEach(() => {
    getTrackedRequestMock.mockReset()
  })

  // AC 1. Fails if the current step is not marked, or if earlier steps are not shown as done
  it('marks the current step and the steps before it as done', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_IN_PREPARATION' })

    const wrapper = await mountPage('en')

    const steps = wrapper.findAll('[data-test="tracking-steps"] li')
    expect(steps.map((step) => step.find('.step-label').text())).toEqual([
      'Received',
      'Site evaluation scheduled',
      'Quote being prepared',
      'Quote sent',
    ])
    expect(steps.map((step) => step.classes()[0])).toEqual(['done', 'done', 'current', 'upcoming'])
    expect(wrapper.get('[aria-current="step"]').text()).toContain('Quote being prepared')
  })

  // AC 1. Fails if the date of the last change is missing or is the request date
  it('shows the date of the last change', async () => {
    getTrackedRequestMock.mockResolvedValue({
      ...REQUEST,
      step: 'EVALUATION_SCHEDULED',
      lastChangedAt: '2026-12-08T15:00:00Z',
    })

    const wrapper = await mountPage('fr')

    expect(wrapper.get('[data-test="tracking-last-changed"]').text()).toBe('8 décembre 2026')
  })

  // AC 2. Fails if the appointment is missing, or shows another date or time
  it('shows the date and time of the site evaluation', async () => {
    getTrackedRequestMock.mockResolvedValue({
      ...REQUEST,
      step: 'EVALUATION_SCHEDULED',
      evaluationStartsAt: '2027-03-15T14:00:00Z',
      evaluationEndsAt: '2027-03-15T16:00:00Z',
    })

    const wrapper = await mountPage('en')

    const expected = new Intl.DateTimeFormat('en', { timeStyle: 'short' })
    const text = wrapper.get('[data-test="tracking-appointment"]').text()
    expect(text).toContain('March 15, 2027')
    expect(text).toContain(expected.format(new Date('2027-03-15T14:00:00Z')))
    expect(text).toContain(expected.format(new Date('2027-03-15T16:00:00Z')))
  })

  // AC 2. Fails if a request without an appointment shows an empty appointment block
  it('shows no appointment before the evaluation is scheduled', async () => {
    getTrackedRequestMock.mockResolvedValue(REQUEST)

    const wrapper = await mountPage('en')

    expect(wrapper.find('[data-test="tracking-appointment"]').exists()).toBe(false)
  })

  // AC 4. Fails if a quote being prepared shows amounts, or no message
  it('says the quote is being prepared and shows no amounts', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_IN_PREPARATION' })

    const wrapper = await mountPage('fr')

    expect(wrapper.get('[data-test="tracking-status"]').text()).toBe('Soumission en préparation')
    expect(wrapper.find('[data-test="tracking-quote-preparing"]').exists()).toBe(true)
    expect(wrapper.find('[data-test="tracking-quote"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('$')
  })

  // AC 3. Fails if a line, the labour, a tax or the total is missing, or not in Canadian dollars
  it('shows each line of the sent quote and its totals in Canadian dollars', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_SENT', quote: SENT_QUOTE })

    const wrapper = await mountPage('en')

    const line = wrapper.get('[data-test="tracking-quote-line"]')
    expect(line.findAll('td').map((cell) => cell.text())).toEqual(['Solar', '2 m²', '$100.00', '$200.00'])
    expect(wrapper.get('[data-test="tracking-quote-labour"]').text()).toContain('$150.00')
    expect(wrapper.get('[data-test="tracking-quote-subtotal"]').text()).toBe('$350.00')
    expect(wrapper.get('[data-test="tracking-quote-gst"]').text()).toBe('$17.50')
    expect(wrapper.get('[data-test="tracking-quote-qst"]').text()).toBe('$34.91')
    expect(wrapper.get('[data-test="tracking-quote-total"]').text()).toBe('$402.41')
    expect(wrapper.find('[data-test="tracking-quote-preparing"]').exists()).toBe(false)
  })

  // AC 3. Fails if the expiry date of the sent quote is missing or is another date
  it('shows when the sent quote expires', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_SENT', quote: SENT_QUOTE })

    const wrapper = await mountPage('fr')

    expect(wrapper.get('[data-test="tracking-quote-expires"]').text()).toBe('Valide jusqu’au 10 janvier 2027')
    expect(wrapper.get('[data-test="tracking-quote-sent"]').text()).toBe('Envoyée le 11 décembre 2026')
  })

  // AC 3 in French: amounts written the Quebec way, taxes named TPS and TVQ
  it('shows the sent quote in French', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_SENT', quote: SENT_QUOTE })

    const wrapper = await mountPage('fr')

    const total = wrapper.get('[data-test="tracking-quote-total"]').text().replace(/\s/g, ' ')
    expect(total).toBe('402,41 $')
    expect(wrapper.get('[data-test="tracking-quote"]').text()).toContain('TPS (5 %)')
    expect(wrapper.get('[data-test="tracking-quote"]').text()).toContain('TVQ (9,975 %)')
  })

  // Fails if a cancelled request still shows the progress steps
  it('shows a cancelled request without the steps', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'CANCELLED' })

    const wrapper = await mountPage('en')

    expect(wrapper.get('[data-test="tracking-status"]').text()).toBe('Cancelled')
    expect(wrapper.find('[data-test="tracking-steps"]').exists()).toBe(false)
  })
})

// US-18: a sent quote is approved from the Client's account; an accepted one says so
describe('TrackingView approval link (US-18)', () => {
  // Fails if the link is missing or opens another quote
  it('links a sent quote to the Client quote page', async () => {
    getTrackedRequestMock.mockResolvedValue({ ...REQUEST, step: 'QUOTE_SENT', quote: SENT_QUOTE })

    const wrapper = await mountPage('fr')

    const link = wrapper.get('[data-test="tracking-quote-approve"]')
    expect(link.text()).toBe('Se connecter pour approuver la soumission')
    expect(wrapper.getComponent(RouterLinkStub).props('to')).toEqual({
      name: 'client-quote',
      params: { quoteId: 56 },
    })
  })

  // Fails if an accepted quote can still be approved from the link
  it('shows an accepted quote as accepted, without the approval link', async () => {
    getTrackedRequestMock.mockResolvedValue({
      ...REQUEST,
      step: 'QUOTE_SENT',
      quote: { ...SENT_QUOTE, status: 'ACCEPTED' },
    })

    const wrapper = await mountPage('en')

    expect(wrapper.get('[data-test="tracking-quote-accepted"]').text()).toBe('You accepted this quote.')
    expect(wrapper.getComponent(RouterLinkStub).props('to')).toEqual({
      name: 'client-schedule', params: { quoteId: 56 },
    })
    expect(wrapper.find('[data-test="tracking-quote-approve"]').exists()).toBe(false)
  })
})
