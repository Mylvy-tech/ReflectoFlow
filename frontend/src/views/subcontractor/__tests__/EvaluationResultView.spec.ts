import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { routeLocationKey } from 'vue-router'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import EvaluationResultView from '../EvaluationResultView.vue'

const { openMock } = vi.hoisted(() => ({
  openMock: vi.fn<(id: number) => Promise<unknown>>(),
}))

vi.mock('@/services/siteEvaluationApiService', () => ({
  SiteEvaluationApiService: class {
    open = openMock
  },
}))

const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille Martin' }

const baseWork = {
  type: 'SITE_EVALUATION',
  id: 5,
  quoteRequestId: 'request-1',
  clientName: 'Marie Tremblay',
  clientPhone: '5145551234',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  startsAt: '2099-01-15T14:00:00Z',
  endsAt: '2099-01-15T16:00:00Z',
  status: 'IN_PROGRESS',
}

// Work returned by the API. Pass a quoteOutcome to simulate a completed evaluation.
function workWith(quoteOutcome?: unknown) {
  if (!quoteOutcome) return baseWork
  return {
    ...baseWork,
    status: 'COMPLETED',
    completedRecord: { completedAt: '2099-01-16T14:00:00Z', quoteOutcome },
  }
}

function mountView(routeId = '5') {
  const pinia = createPinia()
  setActivePinia(pinia)
  const store = useSiteEvaluationStore(pinia)

  const wrapper = mount(EvaluationResultView, {
    global: {
      plugins: [pinia, i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [routeLocationKey as symbol]: { params: { siteEvaluationId: routeId } },
        [accountSessionKey as symbol]: {
          account: shallowRef(subcontractor),
          getToken: async () => 'sub-token',
          signOut: async () => {},
        },
      },
    },
  })

  return { wrapper, store }
}

describe('EvaluationResultView', () => {
  let consoleErrorSpy: ReturnType<typeof vi.spyOn>

  beforeEach(() => {
    i18n.global.locale.value = 'fr'
    openMock.mockResolvedValue(workWith())
    consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => undefined)
  })

  afterEach(() => {
    consoleErrorSpy.mockRestore()
    vi.clearAllMocks()
  })

  it('shows a loading notice first, then the page with a link back to the work list', async () => {
    const { wrapper } = mountView()
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(false)

    await flushPromises()

    expect(openMock).toHaveBeenCalledWith(5)
    expect(wrapper.find('h1').exists()).toBe(true)
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(true)
    expect(wrapper.findComponent(RouterLinkStub).props('to')).toEqual({ name: 'subcontractor-work' })
  })

  it('shows an error and does not call the API when the id in the URL is not valid', async () => {
    const { wrapper } = mountView('abc')
    await flushPromises()

    expect(openMock).not.toHaveBeenCalled()
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(false)
    expect(wrapper.find('.result-card').exists()).toBe(false)
  })

  it('shows an error when the id is zero or negative', async () => {
    const zero = mountView('0')
    await flushPromises()
    expect(openMock).not.toHaveBeenCalled()
    expect(zero.wrapper.find('.result-card').exists()).toBe(false)

    const negative = mountView('-3')
    await flushPromises()
    expect(openMock).not.toHaveBeenCalled()
    expect(negative.wrapper.find('.result-card').exists()).toBe(false)
  })

  it('shows an error and logs it when the API fails with an ApiError', async () => {
    openMock.mockRejectedValue(new ApiError('network'))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-card').exists()).toBe(false)
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(false)
    expect(consoleErrorSpy).toHaveBeenCalledOnce()
  })

  it('shows an error without logging when the failure is not an ApiError', async () => {
    openMock.mockRejectedValue(new Error('boom'))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-card').exists()).toBe(false)
    expect(consoleErrorSpy).not.toHaveBeenCalled()
  })

  it('still shows the saved result when the reload fails', async () => {
  openMock.mockRejectedValue(new ApiError('network'))
  const { wrapper, store } = mountView()
  store.savedResult = {
    siteEvaluationId: 5,
    result: {
      outcome: 'SAVED_QUOTE_READY',
      completedAt: '2099-01-16T14:00:00Z',
      draftQuote: {
        quoteId: 42,
        totalAmount: 345.5,
        status: 'DRAFT',
        materialAmount: 200,
        labourAmount: 100,
        subtotal: 300,
        gstRate: 0.05,
        gstAmount: 15,
        qstRate: 0.09975,
        qstAmount: 29.93,
        labourHours: 2,
        hourlyRate: 50,
      },
      failureCode: null,
      failureDetail: null,
    },
  }
  await flushPromises()

  // GET failed, but submit result is still shown
  expect(wrapper.find('.result-card').exists()).toBe(true)
  expect(wrapper.get('.result-card').text()).toContain('#42')
  expect(wrapper.get('.result-card').text()).toMatch(/345[,.]50/)
  expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(true)
})

  it('shows the draft quote from the result that was just saved', async () => {
    const { wrapper, store } = mountView()
    store.savedResult = {
      siteEvaluationId: 5,
      result: {
        outcome: 'SAVED_QUOTE_READY',
        draftQuote: { quoteId: 42, totalAmount: 345.5, status: 'DRAFT' },
      },
    } as never
    await flushPromises()

    const card = wrapper.get('.result-card')
    expect(wrapper.find('.result-status--success').exists()).toBe(true)
    expect(card.text()).toContain('#42')
    expect(card.text()).toMatch(/345,50/)
    expect(card.text()).toContain('Brouillon')
  })

  it('shows the calculation failure when the saved result has no quote', async () => {
    const { wrapper, store } = mountView()
    store.savedResult = {
      siteEvaluationId: 5,
      result: { outcome: 'SAVED_QUOTE_FAILED' },
    } as never
    await flushPromises()

    expect(wrapper.find('.result-status--warning').exists()).toBe(true)
    expect(wrapper.find('.result-status--success').exists()).toBe(false)
  })

  it('ignores a saved result that belongs to another evaluation', async () => {
    const { wrapper, store } = mountView()
    store.savedResult = {
      siteEvaluationId: 99,
      result: {
        outcome: 'SAVED_QUOTE_READY',
        draftQuote: { quoteId: 42, totalAmount: 345.5, status: 'DRAFT' },
      },
    } as never
    await flushPromises()

    expect(wrapper.find('.result-status--success').exists()).toBe(false)
    expect(wrapper.find('.result-status--warning').exists()).toBe(false)
    expect(wrapper.get('.result-card').text()).not.toContain('#42')
  })

  it('shows the draft quote from the completed evaluation when nothing was just saved', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'DRAFT_READY',
        draftQuote: { quoteId: 7, totalAmount: 100, status: 'DRAFT' },
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()

    const card = wrapper.get('.result-card')
    expect(wrapper.find('.result-status--success').exists()).toBe(true)
    expect(card.text()).toContain('#7')
    expect(card.text()).toMatch(/100,00/)
  })

  it('shows the calculation failure from the completed evaluation', async () => {
    openMock.mockResolvedValue(workWith({ status: 'CALCULATION_FAILED', draftQuote: null }))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-status--warning').exists()).toBe(true)
    expect(wrapper.find('.result-status--success').exists()).toBe(false)
  })

  it('shows the pending message when the evaluation has no quote outcome yet', async () => {
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-status').exists()).toBe(true)
    expect(wrapper.find('.result-status--success').exists()).toBe(false)
    expect(wrapper.find('.result-status--warning').exists()).toBe(false)
  })

  it('shows the pending message when the quote is ready but the draft is missing', async () => {
    openMock.mockResolvedValue(workWith({ status: 'DRAFT_READY', draftQuote: null }))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-status--success').exists()).toBe(false)
    expect(wrapper.find('.result-status--warning').exists()).toBe(false)
    expect(wrapper.find('dl').exists()).toBe(false)
  })

  it('leaves the total empty when the draft quote has no amount', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'DRAFT_READY',
        draftQuote: { quoteId: 8, totalAmount: null, status: 'DRAFT' },
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()

    const values = wrapper.findAll('dd')
    expect(values[0]?.text()).toBe('#8')
    expect(values[1]?.text()).toBe('')
  })

  it('shows the missing film price with failureDetail in French and English', async () => {
    const { wrapper, store } = mountView()
    store.savedResult = {
      siteEvaluationId: 5,
      result: {
        outcome: 'SAVED_QUOTE_FAILED',
        failureCode: 'MISSING_FILM_PRICE',
        failureDetail: 'SOLAR_CONTROL',
      },
    } as never
    await flushPromises()

    expect(wrapper.get('.result-card').text()).toContain('SOLAR_CONTROL')
    expect(wrapper.get('.result-card').text()).toContain('MISSING_FILM_PRICE')

    i18n.global.locale.value = 'en'
    await flushPromises()

    expect(wrapper.get('.result-card').text()).toContain(
      'No price is set for the SOLAR_CONTROL film. Please contact the Owner.',
    )
  })

  it('falls back to failureDetail from completedRecord on reload', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'CALCULATION_FAILED',
        draftQuote: null,
        failureCode: 'MISSING_FILM_PRICE',
        failureDetail: 'PRIVACY_FROST',
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.get('.result-card').text()).toContain('PRIVACY_FROST')
  })

  it('shows labour rate and generic calculation failure messages', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'CALCULATION_FAILED',
        draftQuote: null,
        failureCode: 'MISSING_LABOUR_RATE',
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()
    expect(wrapper.get('.result-card').text()).toContain('MISSING_LABOUR_RATE')

    openMock.mockResolvedValue(
      workWith({
        status: 'CALCULATION_FAILED',
        draftQuote: null,
        failureCode: 'QUOTE_CALCULATION_FAILED',
      }),
    )
    wrapper.unmount()
    const second = mountView()
    await flushPromises()
    expect(second.wrapper.get('.result-card').text()).toContain('QUOTE_CALCULATION_FAILED')
  })

  it('renders line items and tax breakdown for a draft quote', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'DRAFT_READY',
        draftQuote: {
          quoteId: 12,
          materialAmount: 200,
          labourAmount: 100,
          subtotal: 300,
          gstRate: 0.05,
          gstAmount: 15,
          qstRate: 0.09975,
          qstAmount: 29.93,
          totalAmount: 344.93,
          status: 'DRAFT',
          lineItems: [
            {
              description: 'South window film',
              quantity: 4.5,
              unit: 'm²',
              unitPrice: 44.44,
              lineTotal: 200,
            },
          ],
        },
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()

    const text = wrapper.get('.result-card').text()
    expect(text).toContain('South window film')
    expect(text).toContain('5.00%')
    expect(text).toContain('9.975%')
  })

  it('renders SentQuote when the quote has already been sent', async () => {
    openMock.mockResolvedValue(
      workWith({
        status: 'SENT',
        draftQuote: null,
        sentQuote: {
          quoteId: 55,
          sentAt: '2099-01-17T10:00:00Z',
          expiresAt: '2099-02-17T10:00:00Z',
        },
      }),
    )
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-status--warning').exists()).toBe(false)
    expect(wrapper.find('dl').exists()).toBe(false)
  })
  it('keeps the specific film message when GET fails after submit', async () => {
  openMock.mockRejectedValue(new ApiError('network'))
  const { wrapper, store } = mountView()
  store.savedResult = {
    siteEvaluationId: 5,
    result: {
      outcome: 'SAVED_QUOTE_FAILED',
      completedAt: '2099-01-16T14:00:00Z',
      draftQuote: null,
      failureCode: 'MISSING_FILM_PRICE',
      failureDetail: 'SOLAR',
    },
  }
  await flushPromises()

  expect(wrapper.get('.result-card').text()).toMatch(/SOLAR|Protection solaire|Solar/)
  expect(wrapper.find('.result-status--warning').exists()).toBe(true)
})
})