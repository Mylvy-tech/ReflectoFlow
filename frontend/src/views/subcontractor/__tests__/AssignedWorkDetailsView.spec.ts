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
const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille Martin' }

function mountView(siteEvaluationId = 5) {
  return mount(AssignedWorkDetailsView, {
    props: { siteEvaluationId },
    global: {
      plugins: [createPinia(), i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [routerKey as symbol]: { push: vi.fn<Router['push']>() },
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
    getMock.mockResolvedValue({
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
    })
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
    expect(wrapper.get('[data-test="detail-back"]').findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'subcontractor-work' })
  })

  it('clears the previous client while another evaluation loads', async () => {
    getMock.mockResolvedValueOnce({
      type: 'SITE_EVALUATION', id: 5, quoteRequestId: 'request-1', clientName: 'Marie Tremblay', clientPhone: '5145551234',
      street: '123 Rue Principale', city: 'Chambly', province: 'QC', postalCode: 'J3L 1A1',
      startsAt: '2099-01-15T14:00:00Z', endsAt: '2099-01-15T16:00:00Z', status: 'IN_PROGRESS',
    }).mockRejectedValueOnce(new ApiError('not-found'))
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
})
