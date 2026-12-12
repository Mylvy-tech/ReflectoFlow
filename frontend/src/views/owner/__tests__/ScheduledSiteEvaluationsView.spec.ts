import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import { listScheduledSiteEvaluations } from '@/services/siteEvaluationService'
import type { ScheduledSiteEvaluation } from '@/types/siteEvaluation'
import ScheduledSiteEvaluationsView from '../ScheduledSiteEvaluationsView.vue'

vi.mock('@/services/siteEvaluationService', () => ({
  listScheduledSiteEvaluations: vi.fn<typeof listScheduledSiteEvaluations>(),
}))

const listMock = vi.mocked(listScheduledSiteEvaluations)
const owner: Account = { role: 'OWNER', name: 'Leslie N.' }

const evaluation: ScheduledSiteEvaluation = {
  id: 5,
  quoteRequestId: 'request-1',
  clientName: 'Marie Tremblay',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  subcontractorId: 7,
  subcontractorName: 'Camille Martin',
  startsAt: '2099-01-15T14:00:00Z',
  endsAt: '2099-01-15T16:00:00Z',
}

function mountView() {
  return mount(ScheduledSiteEvaluationsView, {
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
}

describe('ScheduledSiteEvaluationsView', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('lists the scheduled evaluations with a link to change each one', async () => {
    listMock.mockResolvedValue([evaluation])
    const wrapper = mountView()
    expect(wrapper.find('[data-test="scheduled-loading"]').exists()).toBe(true)
    await flushPromises()

    const row = wrapper.get('[data-test="scheduled-row"]')
    expect(row.text()).toContain('Marie Tremblay')
    expect(row.text()).toContain('Camille Martin')
    expect(row.text()).toContain('123 Rue Principale, Chambly, QC J3L 1A1')
    expect(row.findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'owner-edit-site-evaluation', params: { siteEvaluationId: 5 } })
  })

  it('does not offer to change an evaluation that already started', async () => {
    listMock.mockResolvedValue([{ ...evaluation, startsAt: '2020-01-15T14:00:00Z', endsAt: '2020-01-15T16:00:00Z' }])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="scheduled-row"]').find('[data-test="scheduled-change"]').exists()).toBe(false)
  })

  it('says when nothing is scheduled', async () => {
    listMock.mockResolvedValue([])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="scheduled-empty"]').text()).toContain('Aucune évaluation planifiée à venir.')
  })

  it('shows an error and tries again', async () => {
    listMock.mockRejectedValueOnce(new ApiError('network')).mockResolvedValueOnce([])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="scheduled-error"]').exists()).toBe(true)
    await wrapper.get('[data-test="scheduled-retry"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-test="scheduled-empty"]').exists()).toBe(true)
  })

})
