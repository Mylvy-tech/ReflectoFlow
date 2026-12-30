import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub, type VueWrapper } from '@vue/test-utils'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'

import ClientQuoteView from '../ClientQuoteView.vue'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import { ApiError } from '@/services/api'
import { approveMyQuote, getMyQuote } from '@/services/clientQuoteService'
import type { ClientQuote } from '@/types/clientQuote'

// US-18 (RFS-19): the API is replaced, each test chooses what it answers
vi.mock('@/services/clientQuoteService', () => ({
  getMyQuote: vi.fn<typeof getMyQuote>(),
  approveMyQuote: vi.fn<typeof approveMyQuote>(),
}))
const getMock = vi.mocked(getMyQuote)
const approveMock = vi.mocked(approveMyQuote)

const SENT: ClientQuote = {
  quoteId: 56,
  status: 'SENT',
  lines: [{ filmType: 'SOLAR', areaSqm: 2, pricePerSqm: 100, lineTotal: 200 }],
  labourAmount: 150,
  subtotal: 350,
  gstAmount: 17.5,
  qstAmount: 34.91,
  totalAmount: 402.41,
  sentAt: '2026-12-18T15:00:00Z',
  expiresAt: '2027-01-17T15:00:00Z',
  respondedAt: null,
  installationScheduled: false,
}
const ACCEPTED: ClientQuote = { ...SENT, status: 'ACCEPTED', respondedAt: '2026-12-21T15:00:00Z' }

let wrapper: VueWrapper | undefined

async function mountPage(locale = 'en') {
  const session: AccountSession = {
    account: ref(null),
    getToken: async () => 'client-token',
    signOut: async () => {},
  }
  const i18n = createI18n({ legacy: false, locale, messages: { fr, en } })
  wrapper = mount(ClientQuoteView, {
    props: { quoteId: 56 },
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: { [accountSessionKey as symbol]: session },
    },
  })
  await flushPromises()
  return wrapper
}

async function approve(page: VueWrapper) {
  await page.get('[data-test="client-quote-approve"]').trigger('click')
  await flushPromises()
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.clearAllMocks()
})

describe('ClientQuoteView (US-18)', () => {
  // The quote is read with the Client's token. Fails if the total or the expiry date is missing.
  it('shows the sent quote with its total, its expiry date and the approve button', async () => {
    getMock.mockResolvedValue(SENT)

    const page = await mountPage()

    expect(getMock).toHaveBeenCalledWith(56, 'client-token', 'en')
    expect(page.get('[data-test="client-quote-status"]').text()).toBe('Waiting for your answer')
    expect(page.get('[data-test="client-quote-total"]').text()).toBe('$402.41')
    expect(page.get('[data-test="client-quote-expires"]').text()).toBe('Valid until January 17, 2027')
    expect(page.find('[data-test="client-quote-approve"]').exists()).toBe(true)
  })

  // AC 1 and AC 2. Fails if the new status or the next step (installation date) is not shown after approving.
  it('approves the quote, then shows it is accepted and that the next step is the installation date', async () => {
    getMock.mockResolvedValue(SENT)
    approveMock.mockResolvedValue(ACCEPTED)
    const page = await mountPage('fr')

    await approve(page)

    expect(approveMock).toHaveBeenCalledWith(56, 'client-token', 'fr')
    expect(page.getComponent(RouterLinkStub).text()).toBe('Rendez-vous d’installation')
    expect(page.getComponent(RouterLinkStub).props('to')).toEqual({
      name: 'client-schedule', params: { quoteId: 56 },
    })
    expect(page.get('[data-test="client-quote-status"]').text()).toBe('Acceptée')
    expect(page.get('[data-test="client-quote-accepted"]').text()).toContain('Soumission acceptée le 21 décembre 2026.')
    expect(page.get('[data-test="client-quote-next-step"]').text()).toBe(
      'Prochaine étape : choisir une date pour votre installation.',
    )
    expect(page.find('[data-test="client-quote-approve"]').exists()).toBe(false)
  })

  it.each([
    ['fr', 'Mes rendez-vous'],
    ['en', 'My appointments'],
  ])('links a scheduled installation to the dashboard without prompting for a date (%s)', async (locale, label) => {
    getMock.mockResolvedValue({ ...ACCEPTED, installationScheduled: true })

    const page = await mountPage(locale)
    const link = page.getComponent(RouterLinkStub)

    expect(link.text()).toBe(label)
    expect(link.props('to')).toEqual({ name: 'client-dashboard' })
    expect(page.find('[data-test="client-quote-next-step"]').exists()).toBe(false)
  })

  // A double click sends one approval only
  it('sends one approval when the button is clicked twice', async () => {
    getMock.mockResolvedValue(SENT)
    let answer: (quote: ClientQuote) => void = () => {}
    approveMock.mockReturnValue(new Promise((resolve) => (answer = resolve)))
    const page = await mountPage()

    await page.get('[data-test="client-quote-approve"]').trigger('click')
    await page.get('[data-test="client-quote-approve"]').trigger('click')
    answer(ACCEPTED)
    await flushPromises()

    expect(approveMock).toHaveBeenCalledTimes(1)
  })

  // AC 3. Fails if an expired quote does not tell the Client to send a new request.
  it('reloads an expired quote and asks for a new quote request', async () => {
    getMock.mockResolvedValueOnce(SENT).mockResolvedValueOnce({ ...SENT, status: 'EXPIRED' })
    approveMock.mockRejectedValue(new ApiError('expired'))
    const page = await mountPage()

    await approve(page)

    expect(page.get('[data-test="client-quote-status"]').text()).toBe('Expired')
    expect(page.get('[data-test="client-quote-expired"]').text()).toContain('Please send a new quote request.')
    expect(page.getComponent(RouterLinkStub).props('to')).toEqual({ name: 'quote-request' })
    expect(page.find('[data-test="client-quote-approve"]').exists()).toBe(false)
  })

  // AC 4. Fails if an already answered quote is not reloaded with its current status.
  it('shows the current status when the quote was already answered', async () => {
    getMock.mockResolvedValueOnce(SENT).mockResolvedValueOnce(ACCEPTED)
    approveMock.mockRejectedValue(new ApiError('server', [], 'clientQuote.notOpen'))
    const page = await mountPage()

    await approve(page)

    expect(page.get('[data-test="client-quote-approval-error"]').text()).toBe(
      'This quote was already answered or withdrawn. It was not changed.',
    )
    expect(page.get('[data-test="client-quote-status"]').text()).toBe('Accepted')
  })

  // AC 5. Fails if the Client is not told to try again, or loses the approve button.
  it('asks to try again later and keeps the quote open when the approval cannot be saved', async () => {
    getMock.mockResolvedValue(SENT)
    approveMock.mockRejectedValue(new ApiError('server', [], 'clientQuote.tryLater'))
    const page = await mountPage()

    await approve(page)

    expect(page.get('[data-test="client-quote-approval-error"]').text()).toBe(
      'Your approval could not be saved right now. Please try again later.',
    )
    expect(page.get('[data-test="client-quote-status"]').text()).toBe('Waiting for your answer')
    expect(page.find('[data-test="client-quote-approve"]').exists()).toBe(true)
  })

  // AC 6. Fails if any quote data is shown to a Client who does not own the quote.
  it('shows only an access denied message when the quote is not theirs', async () => {
    getMock.mockRejectedValue(new ApiError('permission'))

    const page = await mountPage()

    expect(page.get('[data-test="client-quote-denied"]').text()).toContain('not linked to your account')
    expect(page.find('[data-test="client-quote"]').exists()).toBe(false)
    expect(page.text()).not.toContain('$')
  })
})
