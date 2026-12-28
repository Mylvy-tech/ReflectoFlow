import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import {
  assignSiteEvaluation,
  changeSiteEvaluation,
  getNewQuoteRequest,
  getScheduledSiteEvaluation,
  listAssignableSubcontractors,
} from '@/services/siteEvaluationService'
import type { ScheduledSiteEvaluation } from '@/types/siteEvaluation'
import { toLocalInputValue } from '@/utils/validateSiteEvaluation'
import AssignSiteEvaluationView from '../AssignSiteEvaluationView.vue'

vi.mock('@/services/siteEvaluationService', () => ({
  getNewQuoteRequest: vi.fn<typeof getNewQuoteRequest>(),
  assignSiteEvaluation: vi.fn<typeof assignSiteEvaluation>(),
  getScheduledSiteEvaluation: vi.fn<typeof getScheduledSiteEvaluation>(),
  listAssignableSubcontractors: vi.fn<typeof listAssignableSubcontractors>(),
  changeSiteEvaluation: vi.fn<typeof changeSiteEvaluation>(),
}))

const getMock = vi.mocked(getScheduledSiteEvaluation)
const listMock = vi.mocked(listAssignableSubcontractors)
const changeMock = vi.mocked(changeSiteEvaluation)

const scheduled: ScheduledSiteEvaluation = {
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

const owner: Account = { role: 'OWNER', name: 'Leslie N.' }

function mountView() {
  return mount(AssignSiteEvaluationView, {
    props: { siteEvaluationId: '5' },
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

describe('AssignSiteEvaluationView in edit mode', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
    getMock.mockResolvedValue(scheduled)
    listMock.mockResolvedValue([
      { id: 7, fullName: 'Camille Martin' },
      { id: 8, fullName: 'Jules Tremblay' },
    ])
  })

  afterEach(() => {
    vi.clearAllMocks()
    vi.useRealTimers()
  })

  it('shows the current assignment and prefills the form', async () => {
    const wrapper = mountView()
    await flushPromises()

    expect(getMock).toHaveBeenCalledWith(5, 'owner-token', 'fr')
    expect(wrapper.find('h1').text()).toBe('Modifier l’évaluation')
    expect(wrapper.find('[data-test="assign-current"]').text()).toContain('Camille Martin')
    expect((wrapper.find('input[value="7"]').element as HTMLInputElement).checked).toBe(true)
    const saved = new Date(scheduled.startsAt)
    expect(wrapper.get<HTMLInputElement>('#startsAt').element.value)
      .toBe(new Intl.DateTimeFormat('fr-CA', { dateStyle: 'long' }).format(saved))
    expect(wrapper.get<HTMLInputElement>('#startsAt-time').element.value)
      .toBe(`${saved.getHours()} h ${toLocalInputValue(saved).slice(-2)}`)
    expect(wrapper.find('button[type="submit"]').text()).toBe('Enregistrer les changements')
  })

  it('reassigns an evaluation that starts later this minute without dropping its seconds', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2099-01-15T14:00:05Z'))
    const upcoming = { ...scheduled, startsAt: '2099-01-15T14:00:40Z' }
    getMock.mockResolvedValue(upcoming)
    changeMock.mockResolvedValue({
      quoteRequestId: 'request-1',
      quoteRequestStatus: 'EVALUATION_SCHEDULED',
      subcontractorId: 8,
      subcontractorName: 'Jules Tremblay',
      startsAt: upcoming.startsAt,
      endsAt: scheduled.endsAt,
    })
    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('input[value="8"]').setValue(true)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(changeMock).toHaveBeenCalledWith(5, {
      subcontractorId: 8,
      startsAt: upcoming.startsAt,
    }, 'owner-token', 'fr')
    const success = wrapper.find('[data-test="assign-success"]')
    expect(success.text()).toContain('Évaluation modifiée')
    expect(success.text()).toContain('Jules Tremblay')
    expect(wrapper.find('[data-test="assign-back"]').findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'owner-scheduled-evaluations' })
  })

  it('asks for a new future date when a missed visit is given to another Subcontractor', async () => {
    getMock.mockResolvedValue({ ...scheduled, startsAt: '2020-01-15T14:00:00Z', endsAt: '2020-01-15T16:00:00Z' })
    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('input[value="8"]').setValue(true)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('#startsAt-error').exists()).toBe(true)
    expect(changeMock).not.toHaveBeenCalled()

    await wrapper.get('#startsAt-time').setValue('')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(wrapper.get('#startsAt-error').text()).toBe('Choisissez une date et une heure à venir.')
    expect(changeMock).not.toHaveBeenCalled()
  })

  it('explains that an evaluation that is no longer scheduled cannot be changed', async () => {
    changeMock.mockRejectedValue(new ApiError('validation', [{
      field: 'siteEvaluationId',
      message: 'Cette évaluation ne peut plus être modifiée.',
      code: 'siteEvaluation.notChangeable',
    }]))
    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('[data-test="assign-error"]').text())
      .toBe('Cette évaluation ne peut plus être modifiée. Actualisez la liste des évaluations planifiées.')
  })

  it('links back to the scheduled evaluations when the evaluation is not found', async () => {
    getMock.mockRejectedValue(new ApiError('not-found'))
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="assign-load-error"]').exists()).toBe(true)
    expect(wrapper.findComponent(RouterLinkStub).props('to')).toEqual({ name: 'owner-scheduled-evaluations' })
  })
})
