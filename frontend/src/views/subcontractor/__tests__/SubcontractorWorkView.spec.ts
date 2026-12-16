import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import {
  dismissNotification,
  listMyCompletedWork,
  listMyNotifications,
  listMyWork,
} from '@/services/subcontractorWorkService'
import type { AssignedWork, WorkNotification } from '@/types/subcontractorWork'
import SubcontractorWorkView from '../SubcontractorWorkView.vue'

vi.mock('@/services/subcontractorWorkService', () => ({
  listMyWork: vi.fn<typeof listMyWork>(),
  listMyCompletedWork: vi.fn<typeof listMyCompletedWork>(),
  listMyNotifications: vi.fn<typeof listMyNotifications>(),
  dismissNotification: vi.fn<typeof dismissNotification>(),
}))

const workMock = vi.mocked(listMyWork)
const completedMock = vi.mocked(listMyCompletedWork)
const notificationsMock = vi.mocked(listMyNotifications)
const dismissMock = vi.mocked(dismissNotification)

const evaluation: AssignedWork = {
  type: 'SITE_EVALUATION',
  id: 5,
  clientName: 'Marie Tremblay',
  clientPhone: '5145551234',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  startsAt: '2099-01-15T14:00:00Z',
  endsAt: '2099-01-15T16:00:00Z',
  status: 'IN_PROGRESS',
  quoteRequestId: 'request-1',
}

// Adjust the completedRecord fields below if your type is different
const completedEvaluation = {
  ...evaluation,
  id: 9,
  clientName: 'Jean Gagnon',
  status: 'COMPLETED',
  completedRecord: {
    completedAt: '2099-01-16T14:00:00Z',
    installationDifficulty: 'EASY',
    expectedWorkHours: 3,
    siteNotes: null,
    windowMeasurements: [],
    quoteOutcome: { status: 'CALCULATION_FAILED', draftQuote: null },
  },
} as unknown as AssignedWork

const moved: WorkNotification = {
  id: 3,
  kind: 'RESCHEDULED',
  siteEvaluationId: 5,
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  previousStartsAt: '2099-01-14T14:00:00Z',
  newStartsAt: '2099-01-15T14:00:00Z',
  createdAt: '2099-01-10T12:00:00Z',
}

const removed: WorkNotification = { ...moved, id: 4, kind: 'REASSIGNED', newStartsAt: null }

const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille Martin' }

function mountView(ensureLinked?: () => Promise<void>) {
  return mount(SubcontractorWorkView, {
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: {
          account: shallowRef(subcontractor),
          getToken: async () => 'sub-token',
          signOut: async () => {},
          ensureLinked,
        },
      },
    },
  })
}

describe('SubcontractorWorkView', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
    workMock.mockResolvedValue([evaluation])
    completedMock.mockResolvedValue([])
    notificationsMock.mockResolvedValue([])
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('lists the assigned site evaluations with the address, a phone link and their details', async () => {
    const wrapper = mountView()
    expect(wrapper.find('[data-test="work-loading"]').exists()).toBe(true)
    await flushPromises()

    const item = wrapper.get('[data-test="work-item"]')
    expect(item.find('h3').text()).toBe('Marie Tremblay')
    expect(item.text()).toContain('123 Rue Principale, Chambly, QC J3L 1A1')
    expect(item.text()).toContain('Évaluation de chantier')
    expect(item.get('[data-test="work-phone"]').attributes('href')).toBe('tel:5145551234')
    expect(item.get('[data-test="work-phone"]').text()).toBe('514 555-1234')
    expect(item.findComponent(RouterLinkStub).props('to'))
      .toEqual({ name: 'subcontractor-site-evaluation', params: { siteEvaluationId: 5 } })
    expect(workMock).toHaveBeenCalledWith('sub-token', 'fr')
    expect(completedMock).toHaveBeenCalledWith('sub-token', 'fr')
  })

  it('waits for the account to be linked, then loads the assignments', async () => {
    let finishLink!: () => void
    const ensureLinked = vi.fn<() => Promise<void>>(() => new Promise((resolve) => { finishLink = resolve }))
    const wrapper = mountView(ensureLinked)
    await flushPromises()

    expect(workMock).not.toHaveBeenCalled()
    expect(completedMock).not.toHaveBeenCalled()
    expect(wrapper.find('[data-test="work-loading"]').exists()).toBe(true)

    finishLink()
    await flushPromises()

    expect(workMock).toHaveBeenCalledOnce()
    expect(completedMock).toHaveBeenCalledOnce()
    expect(wrapper.find('[data-test="work-item"]').exists()).toBe(true)
  })

  it('links again when the Subcontractor retries after a failed link', async () => {
    const ensureLinked = vi.fn<() => Promise<void>>()
      .mockRejectedValueOnce(new ApiError('network'))
      .mockResolvedValueOnce(undefined)
    const wrapper = mountView(ensureLinked)
    await flushPromises()

    expect(wrapper.find('[data-test="work-load-error"]').exists()).toBe(true)
    expect(workMock).not.toHaveBeenCalled()

    await wrapper.get('[data-test="work-load-error"] button').trigger('click')
    await flushPromises()

    expect(ensureLinked).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-test="work-item"]').exists()).toBe(true)
  })

  it('says when no work is assigned', async () => {
    workMock.mockResolvedValue([])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="work-empty"]').text()).toBe('Aucun travail assigné pour le moment.')
  })

  it('says when there is no completed work', async () => {
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="completed-work-empty"]').exists()).toBe(true)
    expect(wrapper.find('[data-test="completed-work-item"]').exists()).toBe(false)
  })

  it('uses the saved quote status for completed rows without evaluation details', async () => {
    const row = { ...completedEvaluation, completedRecord: undefined }
    completedMock.mockResolvedValue([
      { ...row, id: 1, quoteStatus: 'SENT' },
      { ...row, id: 2, quoteStatus: 'DRAFT_READY' },
      { ...row, id: 3, quoteStatus: 'UNKNOWN' },
      { ...row, id: 4 },
    ])
    const wrapper = mountView()
    await flushPromises()
    const labels = () => wrapper.findAll('[data-test="completed-work-item"] .record-status').map(el => el.text())
    expect(labels()).toEqual(['Terminée et envoyée', 'Non envoyée', 'Non envoyée', 'Non envoyée'])
    i18n.global.locale.value = 'en'
    await flushPromises()
    expect(labels()).toEqual(['Finished and sent', 'Not sent', 'Not sent', 'Not sent'])
  })

  it('lists completed work separately from upcoming work', async () => {
    completedMock.mockResolvedValue([completedEvaluation])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.findAll('[data-test="work-item"]')).toHaveLength(1)
    expect(wrapper.findAll('[data-test="completed-work-item"]')).toHaveLength(1)
    expect(wrapper.get('[data-test="completed-work-item"]').text()).toContain('Jean Gagnon')
    expect(wrapper.get('[data-test="completed-work-item"] .record-status').text()).toBe('Non envoyée')
    expect(wrapper.find('[data-test="completed-work-empty"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="completed-details"]').exists()).toBe(true)
  })

  it('shows what changed and hides a notification once dismissed', async () => {
    notificationsMock.mockResolvedValue([moved, removed])
    dismissMock.mockResolvedValue(undefined)
    const wrapper = mountView()
    await flushPromises()

    const notices = wrapper.findAll('[data-test="work-notification"]')
    expect(notices[0]?.text()).toContain('Évaluation déplacée')
    expect(notices[0]?.text()).toContain('Déplacée du')
    expect(notices[1]?.text()).toContain('Évaluation retirée de votre horaire')
    expect(notices[1]?.text()).toContain('Elle était prévue le')

    await notices[0]!.get('[data-test="work-dismiss"]').trigger('click')
    await flushPromises()

    expect(dismissMock).toHaveBeenCalledWith(3, 'sub-token', 'fr')
    expect(wrapper.findAll('[data-test="work-notification"]')).toHaveLength(1)
  })

  it('keeps the notification when it cannot be dismissed', async () => {
    notificationsMock.mockResolvedValue([moved])
    dismissMock.mockRejectedValue(new ApiError('network'))
    const wrapper = mountView()
    await flushPromises()

    await wrapper.get('[data-test="work-dismiss"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-test="work-dismiss-error"]').exists()).toBe(true)
    expect(wrapper.findAll('[data-test="work-notification"]')).toHaveLength(1)
  })

  it('explains a load error and tries again', async () => {
    workMock.mockRejectedValueOnce(new ApiError('permission'))
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.get('[data-test="work-load-error"]').text()).toContain('compte de sous-traitant')

    workMock.mockRejectedValueOnce(new ApiError('network'))
    await wrapper.get('button').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-test="work-load-error"]').text()).toContain('inaccessible')

    workMock.mockRejectedValueOnce(new Error('boom'))
    await wrapper.get('button').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-test="work-load-error"]').text()).toContain('n’a pas pu être chargé')

    await wrapper.get('button').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-test="work-item"]').exists()).toBe(true)
  })
})
