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

const { openMock } = vi.hoisted(() => ({ openMock: vi.fn() }))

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
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
    openMock.mockResolvedValue(workWith())
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows a loading notice first, then the page with a link back to the work list', async () => {
    const { wrapper } = mountView()
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(false)

    await flushPromises()

    expect(openMock).toHaveBeenCalledWith(5)
    expect(wrapper.find('h1').exists()).toBe(true)
    expect(wrapper.get('[data-test="result-back-to-work"]').exists()).toBe(true)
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
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    openMock.mockRejectedValue(new ApiError('network'))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-card').exists()).toBe(false)
    expect(wrapper.find('[data-test="result-back-to-work"]').exists()).toBe(false)
    expect(spy).toHaveBeenCalledOnce()
    spy.mockRestore()
  })

  it('shows an error without logging when the failure is not an ApiError', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    openMock.mockRejectedValue(new Error('boom'))
    const { wrapper } = mountView()
    await flushPromises()

    expect(wrapper.find('.result-card').exists()).toBe(false)
    expect(spy).not.toHaveBeenCalled()
    spy.mockRestore()
  })

  it('still shows the saved result when the reload fails', async () => {
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    openMock.mockRejectedValue(new ApiError('network'))
    const { wrapper, store } = mountView()
    store.savedResult = {
      siteEvaluationId: 5,
      result: {
        outcome: 'SAVED_QUOTE_READY',
        draftQuote: { quoteId: 42, totalAmount: 345.5, status: 'DRAFT' },
      },
    } as never
    await flushPromises()

    expect(wrapper.find('.result-status--success').exists()).toBe(true)
    expect(wrapper.get('.result-card').text()).toContain('#42')
    spy.mockRestore()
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
    expect(card.text()).toContain('DRAFT')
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
})