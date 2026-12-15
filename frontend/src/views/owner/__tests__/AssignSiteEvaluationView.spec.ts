import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import fr from '@/i18n/fr.json'
import { i18n } from '@/i18n'
import { ApiError } from '@/services/api'
import {
  assignSiteEvaluation,
  getNewQuoteRequest,
  listAssignableSubcontractors,
} from '@/services/siteEvaluationService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import AssignSiteEvaluationView from '../AssignSiteEvaluationView.vue'

vi.mock('@/services/siteEvaluationService', () => ({
  getNewQuoteRequest: vi.fn<typeof getNewQuoteRequest>(),
  listAssignableSubcontractors: vi.fn<typeof listAssignableSubcontractors>(),
  assignSiteEvaluation: vi.fn<typeof assignSiteEvaluation>(),
}))

const getRequestMock = vi.mocked(getNewQuoteRequest)
const listMock = vi.mocked(listAssignableSubcontractors)
const assignMock = vi.mocked(assignSiteEvaluation)

const request: NewQuoteRequest = {
  quoteRequestId: 'request-1',
  name: 'Marie Tremblay',
  street: '123 Rue Principale',
  city: 'Chambly',
  province: 'QC',
  postalCode: 'J3L 1A1',
  projectType: 'RESIDENTIAL',
  requestedAt: '2026-11-02T10:00:00Z',
}

const owner: Account = { role: 'OWNER', name: 'Leslie N.' }

function mountView(token: string | null = 'owner-token') {
  return mount(AssignSiteEvaluationView, {
    props: { quoteRequestId: 'request-1' },
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: {
          account: shallowRef(owner),
          getToken: async () => token,
          signOut: async () => {},
        },
      },
    },
  })
}

async function fillAndSubmit(wrapper: ReturnType<typeof mountView>, startsAt = '2099-01-15T09:00') {
  await wrapper.find('input[name="subcontractorId"][value="7"]').setValue(true)
  await wrapper.find('#startsAt').setValue(startsAt)
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

describe('AssignSiteEvaluationView', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'fr'
    getRequestMock.mockResolvedValue(request)
    listMock.mockResolvedValue([
      { id: 7, fullName: 'Camille Martin' },
      { id: 8, fullName: 'Jules Tremblay' },
    ])
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('shows the request and the active Subcontractors', async () => {
    const wrapper = mountView()
    expect(wrapper.find('[data-test="assign-loading"]').exists()).toBe(true)
    await flushPromises()

    expect(wrapper.find('h3').text()).toBe('Marie Tremblay')
    expect(wrapper.find('[data-test="assign-request-address"]').text()).toBe('123 Rue Principale, Chambly, QC J3L 1A1')
    expect(wrapper.findAll('.choice').map((choice) => choice.text())).toEqual([
      'Camille Martin',
      'Jules Tremblay',
    ])
    expect(wrapper.findAll('input[type="radio"]').every((radio) => radio.attributes('name') === 'subcontractorId')).toBe(true)
    expect(getRequestMock).toHaveBeenCalledWith('request-1', 'owner-token', 'fr')
  })

  it('assigns the evaluation and confirms it', async () => {
    assignMock.mockResolvedValue({
      quoteRequestId: 'request-1',
      quoteRequestStatus: 'EVALUATION_SCHEDULED',
      subcontractorId: 7,
      subcontractorName: 'Camille Martin',
      startsAt: '2099-01-15T14:00:00Z',
      endsAt: '2099-01-15T16:00:00Z',
    })
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper)

    expect(assignMock).toHaveBeenCalledWith('request-1', {
      subcontractorId: 7,
      startsAt: new Date('2099-01-15T09:00').toISOString(),
    }, 'owner-token', 'fr')
    const success = wrapper.find('[data-test="assign-success"]')
    expect(success.text()).toContain('Évaluation assignée')
    expect(success.text()).toContain('Camille Martin')
    expect(success.text()).toContain('Évaluation planifiée')
    expect(success.text()).toContain('123 Rue Principale, Chambly, QC J3L 1A1')
    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.findComponent(RouterLinkStub).props('to')).toEqual({ name: 'owner-new-quote-requests' })
  })

  it('asks for the fields and sends nothing when the form is empty', async () => {
    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('#subcontractorId-error').text()).toBe('Choisissez un sous-traitant.')
    expect(wrapper.find('#startsAt-error').text()).toBe('Choisissez une date et une heure.')
    expect(assignMock).not.toHaveBeenCalled()
  })

  it('refuses a date in the past before calling the API', async () => {
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper, '2020-01-15T09:00')

    expect(wrapper.find('#startsAt-error').text()).toBe('Choisissez une date et une heure à venir.')
    expect(assignMock).not.toHaveBeenCalled()
  })

  it('warns that the Subcontractor is already booked', async () => {
    assignMock.mockRejectedValue(new ApiError('validation', [
      { field: 'subcontractorId', message: 'Booked', code: 'siteEvaluation.subcontractor.unavailable' },
    ]))
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper)

    const notice = wrapper.find('#subcontractorId-error')
    expect(notice.classes()).toContain('owner-notice--warning')
    expect(notice.text()).toContain('Sous-traitant non disponible')
    expect(notice.text()).toContain('déjà une évaluation à ce moment-là')
    expect(wrapper.find('[data-test="assign-success"]').exists()).toBe(false)
  })

  it('says when the chosen Subcontractor is no longer available', async () => {
    assignMock.mockRejectedValue(new ApiError('validation', [
      { field: 'subcontractorId', message: 'Gone', code: 'siteEvaluation.subcontractor.notAssignable' },
    ]))
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper)

    const notice = wrapper.find('#subcontractorId-error')
    expect(notice.text()).toContain('Sous-traitant non disponible')
    expect(notice.text()).toContain('Ce sous-traitant n’est plus disponible. Choisissez un autre sous-traitant.')
    expect(wrapper.find('[data-test="assign-error"]').exists()).toBe(false)
  })

  it('says when the request is no longer new', async () => {
    assignMock.mockRejectedValue(new ApiError('validation', [
      { field: 'quoteRequestId', message: 'Handled', code: 'siteEvaluation.quoteRequest.notNew' },
    ]))
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper)

    expect(wrapper.find('[data-test="assign-error"]').text()).toContain('n’est plus une nouvelle demande')
  })

  it.each([
    [new ApiError('network'), 'Le serveur est inaccessible'],
    [new ApiError('permission'), 'Connectez-vous comme propriétaire'],
    [new ApiError('server'), 'n’a pas pu être confirmée'],
  ])('shows a message when the assignment fails (%s)', async (error, message) => {
    assignMock.mockRejectedValue(error)
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper)

    expect(wrapper.find('[data-test="assign-error"]').text()).toContain(message)
  })

  it('asks to add a Subcontractor when none is active', async () => {
    listMock.mockResolvedValue([])
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="assign-no-subcontractor"]').exists()).toBe(true)
    expect(wrapper.find('form').exists()).toBe(false)
  })

  it.each([
    [new ApiError('not-found'), 'n’existe pas ou n’est plus une nouvelle demande'],
    [new ApiError('network'), 'Le serveur est inaccessible'],
    [new ApiError('server'), 'n’a pas pu être chargée'],
  ])('shows a message when the request cannot be loaded (%s)', async (error, message) => {
    getRequestMock.mockRejectedValue(error)
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('[data-test="assign-load-error"]').text()).toContain(message)
  })

  it('does not call the API when nobody is signed in', async () => {
    const wrapper = mountView(null)
    await flushPromises()

    expect(wrapper.find('[data-test="assign-load-error"]').text()).toContain('Connectez-vous comme propriétaire')
    expect(getRequestMock).not.toHaveBeenCalled()
  })

  it('writes the texts in English', async () => {
    i18n.global.locale.value = 'en'
    const wrapper = mountView()
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Assign a site evaluation')
    expect(wrapper.find('button[type="submit"]').text()).toBe('Assign the evaluation')
  })
})

// US-66: the assign evaluation form uses the shared form layout
describe('form layout', () => {
  it('shows the title above the card and the form inside the card', async () => {
    i18n.global.locale.value = 'fr'
    getRequestMock.mockResolvedValue(request)
    listMock.mockResolvedValue([{ id: 7, fullName: 'Camille Martin' }])
    const wrapper = mountView()
    await flushPromises()

    const card = wrapper.get('[data-test="form-page-card"]')
    expect(card.find('form').exists()).toBe(true)
    expect(card.find('h1').exists()).toBe(false)
    expect(wrapper.get('[data-test="form-page"] h1').text()).toBe(fr.siteEvaluation.title)
  })
})
