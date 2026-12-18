import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { routerKey, type Router } from 'vue-router'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import { getAssignedSiteEvaluation } from '@/services/subcontractorWorkService'
import AssignedWorkDetailsView from '../AssignedWorkDetailsView.vue'

vi.mock('@/services/subcontractorWorkService', () => ({
  getAssignedSiteEvaluation: vi.fn<typeof getAssignedSiteEvaluation>(),
}))

const getMock = vi.mocked(getAssignedSiteEvaluation)
const pushMock = vi.fn<Router['push']>()
const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille Martin' }

const inProgress = {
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
} as const

function completed(quoteOutcome: unknown, siteNotes: string | null = null) {
  return {
    ...inProgress,
    status: 'COMPLETED',
    completedRecord: {
      completedAt: '2099-01-16T14:00:00Z',
      installationDifficulty: 'EASY',
      expectedWorkHours: 3,
      siteNotes,
      windowMeasurements: [
        {
          id: 1,
          location: 'Salon',
          width: 120,
          height: 80,
          quantity: 2,
          surfaceType: 'GLASS',
          recommendedFilm: 'REFLECTIVE',
          materialAmount: 4.5,
          materialUnit: 'm²',
        },
      ],
      quoteOutcome,
    },
  } as never
}

function mountView(siteEvaluationId = 5) {
  return mount(AssignedWorkDetailsView, {
    props: { siteEvaluationId },
    global: {
      plugins: [createPinia(), i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [routerKey as symbol]: { push: pushMock },
        [accountSessionKey as symbol]: {
          account: shallowRef(subcontractor),
          getToken: async () => 'sub-token',
          signOut: async () => {},
        },
      },
    },
  })
}

describe('AssignedWorkDetailsView', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows the evaluation the Subcontractor goes to', async () => {
    getMock.mockResolvedValue(inProgress)
    const wrapper = mountView()
    expect(wrapper.find('[data-test="detail-loading"]').exists()).toBe(true)
    await flushPromises()

    expect(getMock).toHaveBeenCalledWith(5, 'sub-token', 'fr')
    expect(wrapper.find('h1').text()).toBe('Détails du travail')
    expect(wrapper.find('.owner-page-heading p').text()).toContain('Marie Tremblay')
    const card = wrapper.get('[data-test="detail-card"]')
    expect(card.text()).toContain('Marie Tremblay')
    expect(card.text()).toContain('À faire')
    expect(card.text()).toContain('123 Rue Principale, Chambly, QC J3L 1A1')
    expect(card.get('[data-test="detail-phone"]').attributes('href')).toBe('tel:5145551234')
    expect(card.get('[data-test="detail-phone"]').text()).toBe('514 555-1234')
    expect(wrapper.get('[data-test="detail-back"]').findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'subcontractor-work' })
  })

  it('clears the previous client while another evaluation loads', async () => {
    getMock.mockResolvedValueOnce(inProgress).mockRejectedValueOnce(new ApiError('not-found'))
    const wrapper = mountView()
    await flushPromises()
    expect(wrapper.text()).toContain('Marie Tremblay')

    await wrapper.setProps({ siteEvaluationId: 6 })
    await flushPromises()

    expect(getMock).toHaveBeenLastCalledWith(6, 'sub-token', 'fr')
    expect(wrapper.text()).not.toContain('Marie Tremblay')
  })

  it('tells a Subcontractor when the evaluation is no longer theirs', async () => {
    getMock.mockRejectedValue(new ApiError('not-found'))
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="detail-load-error"]').text()).toBe('Cette évaluation est indisponible ou ne vous est plus assignée.')
    expect(wrapper.find('[data-test="detail-card"]').exists()).toBe(false)
  })

  it('shows a load error when the request fails', async () => {
    getMock.mockRejectedValue(new ApiError('network'))
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="detail-load-error"]').exists()).toBe(true)
    expect(wrapper.find('[data-test="detail-card"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="detail-back"]').exists()).toBe(true)
  })

  it('lets the Subcontractor start recording an evaluation in progress', async () => {
    getMock.mockResolvedValue(inProgress)
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('#visit-title').exists()).toBe(true)
    expect(wrapper.find('[data-test="completed-evaluation"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="quote-outcome"]').exists()).toBe(false)

    await wrapper.get('#visit-title').element.parentElement!.querySelector('button')!.click()
    await flushPromises()

    expect(pushMock).toHaveBeenCalledWith({
      name: 'subcontractor-surface-evaluation',
      params: { siteEvaluationId: 5 },
    })
  })

  it('shows the completed record without the record button', async () => {
    getMock.mockResolvedValue(
      completed({ status: 'CALCULATION_FAILED', draftQuote: null }, 'Fenêtre difficile d’accès'),
    )
    const wrapper = mountView()
    await flushPromises()

    const record = wrapper.get('[data-test="completed-evaluation"]')
    expect(record.text()).toContain('EASY')
    expect(record.text()).toContain('3')
    expect(record.text()).toContain('Fenêtre difficile d’accès')
    expect(record.text()).toContain('Salon')
    expect(record.text()).toContain('120')
    expect(record.text()).toContain('80')
    expect(wrapper.find('#visit-title').exists()).toBe(false)
    expect(wrapper.get('[data-test="detail-card"]').text()).not.toContain('À faire')
  })

  it('hides the site notes when there are none', async () => {
    getMock.mockResolvedValue(completed({ status: 'CALCULATION_FAILED', draftQuote: null }, null))
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="completed-evaluation"]').text()).not.toContain('Fenêtre difficile')
    expect(wrapper.get('[data-test="completed-evaluation"]').findAll('.detail-list p')).toHaveLength(2)
  })

  it('shows a sent quote after reopening work', async () => {
    getMock.mockResolvedValue(completed({
      status: 'SENT',
      sentQuote: { quoteId: 42, sentAt: '2026-12-01T12:00:00Z', expiresAt: '2026-12-31T12:00:00Z' },
    }))
    const wrapper = mountView()
    await flushPromises()
    const quote = wrapper.get('[data-test=quote-outcome]')
    expect(wrapper.get('[data-test="detail-card"]').text()).toContain('Terminée et envoyée')
    expect(quote.get('[role=status]').text()).toContain('42')
    expect(quote.text()).toContain('2026')
  })

  it('shows the draft quote with its id, total and draft status', async () => {
    getMock.mockResolvedValue(
      completed({
        status: 'DRAFT_READY',
        draftQuote: { quoteId: 42, totalAmount: 345.5 },
      }),
    )
    const wrapper = mountView()
    await flushPromises()

    const quote = wrapper.get('[data-test="quote-outcome"]')
    expect(quote.find('.quote-success').exists()).toBe(true)
    const card = wrapper.get('[data-test="detail-card"]')
    expect(card.text()).toContain('Non envoyée')
    wrapper.getComponent({ name: 'QuoteReview' }).vm.$emit('sent', 42)
    await flushPromises()
    expect(card.text()).toContain('Terminée et envoyée')
    expect(quote.text()).toContain('42')
    expect(quote.text()).toMatch(/345,50/)
  })

  it('shows an error when the quote calculation failed', async () => {
    getMock.mockResolvedValue(completed({ status: 'CALCULATION_FAILED', draftQuote: null }))
    const wrapper = mountView()
    await flushPromises()

    const quote = wrapper.get('[data-test="quote-outcome"]')
    expect(quote.find('.quote-success').exists()).toBe(false)
    expect(quote.text().length).toBeGreaterThan(0)
  })

  it('shows the missing film price details from the completed evaluation', async () => {
    getMock.mockResolvedValue(
      completed({
        status: 'CALCULATION_FAILED',
        draftQuote: null,
        failureCode: 'MISSING_FILM_PRICE',
        failureDetail: 'SOLAR_CONTROL',
      }),
    )
    const wrapper = mountView()
    await flushPromises()

    const quote = wrapper.get('[data-test="quote-outcome"]')
    expect(quote.text()).toContain('SOLAR_CONTROL')
    expect(quote.text()).toContain('MISSING_FILM_PRICE')

    i18n.global.locale.value = 'en'
    await flushPromises()

    expect(quote.text()).toContain(
      'No price is set for the SOLAR_CONTROL film. Please contact the Owner.',
    )
  })

  it('shows the missing labour rate code on reopen', async () => {
    getMock.mockResolvedValue(
      completed({
        status: 'CALCULATION_FAILED',
        draftQuote: null,
        failureCode: 'MISSING_LABOUR_RATE',
      }),
    )
    const wrapper = mountView()
    await flushPromises()

    const quote = wrapper.get('[data-test="quote-outcome"]')
    expect(quote.text()).toContain('MISSING_LABOUR_RATE')
  })

  it('shows a fallback message when the quote status is unknown', async () => {
    getMock.mockResolvedValue(completed({ status: 'SOMETHING_ELSE', draftQuote: null }))
    const wrapper = mountView()
    await flushPromises()

    const quote = wrapper.get('[data-test="quote-outcome"]')
    expect(quote.find('.quote-success').exists()).toBe(false)
    expect(quote.find('p').exists()).toBe(true)
  })

  it('formats the quote total in English when the language changes', async () => {
    i18n.global.locale.value = 'en'
    getMock.mockResolvedValue(
      completed({
        status: 'DRAFT_READY',
        draftQuote: { quoteId: 42, totalAmount: 345.5 },
      }),
    )
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="quote-outcome"]').text()).toContain('$345.50')
  })
})