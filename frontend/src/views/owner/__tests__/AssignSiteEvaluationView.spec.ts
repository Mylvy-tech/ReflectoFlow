import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { nextTick, shallowRef } from 'vue'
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

function mountView(token: string | null = 'owner-token', attachTo?: HTMLElement) {
  return mount(AssignSiteEvaluationView, {
    attachTo,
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

async function fillAndSubmit(wrapper: ReturnType<typeof mountView>, time = '9 h 00') {
  await wrapper.find('input[name="subcontractorId"][value="7"]').setValue(true)
  await wrapper.get('#startsAt-calendar-toggle').trigger('click')
  await wrapper.get('[aria-current="date"]').trigger('click')
  await wrapper.get('#startsAt-time').setValue(time)
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

describe('AssignSiteEvaluationView', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date(2099, 0, 15, 8, 25))
    i18n.global.locale.value = 'fr'
    getRequestMock.mockResolvedValue(request)
    listMock.mockResolvedValue([
      { id: 7, fullName: 'Camille Martin' },
      { id: 8, fullName: 'Jules Tremblay' },
    ])
  })

  afterEach(() => {
    vi.clearAllMocks()
    vi.useRealTimers()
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

  it('rejects missing or impossible dates and reads typed dates as day, month, year', async () => {
    const wrapper = mountView()
    await flushPromises()

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('#subcontractorId-error').text()).toBe('Choisissez un sous-traitant.')
    expect(wrapper.find('#startsAt-error').text()).toBe('Choisissez une date et une heure.')
    expect(assignMock).not.toHaveBeenCalled()

    await wrapper.get('#startsAt').setValue('31-02-2099')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(wrapper.get('#startsAt-error').text()).toBe('Saisissez une date valide au format JJ-MM-AAAA.')
    expect(assignMock).not.toHaveBeenCalled()

    const date = wrapper.get<HTMLInputElement>('#startsAt')
    expect(date.attributes('placeholder')).toBe('JJ-MM-AAAA')
    await date.setValue('03-08-2099')
    await date.trigger('blur')
    expect(date.element.value).toBe('3 août 2099')
    i18n.global.locale.value = 'en'
    await nextTick()
    expect(date.attributes('placeholder')).toBe('DD-MM-YYYY')
    expect(date.element.value).toBe('August 3, 2099')
  })

  it('refuses a date in the past before calling the API', async () => {
    const wrapper = mountView()
    await flushPromises()

    await fillAndSubmit(wrapper, '8 h 00')

    expect(wrapper.find('#startsAt-time-error').text()).toBe('Choisissez une date et une heure à venir.')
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

  it('localizes the open picker and keeps a keyboard-selected future minute on the same day', async () => {
    const wrapper = mountView('owner-token', document.body)
    await flushPromises()

    const date = wrapper.get<HTMLInputElement>('input#startsAt')
    const calendarTrigger = wrapper.get('#startsAt-calendar-toggle')
    const time = wrapper.get<HTMLInputElement>('#startsAt-time')
    expect(date.element.required).toBe(true)
    await date.setValue('15-01-2099')
    await date.trigger('blur')
    expect(date.element.value).toBe('15 janvier 2099')
    await calendarTrigger.trigger('click')
    const year = wrapper.get<HTMLSelectElement>('select[aria-label="Année"]')
    await year.setValue('2100')
    expect(wrapper.get('[role="grid"]').attributes('aria-label')).toBe('janvier 2100')
    await year.setValue('other')
    const otherYear = wrapper.get('input[aria-label="Année"]')
    await otherYear.setValue('2120')
    await otherYear.trigger('keydown', { key: 'Enter' })
    expect(wrapper.get('[role="grid"]').attributes('aria-label')).toBe('janvier 2120')
    expect(assignMock).not.toHaveBeenCalled()
    await wrapper.get('select[aria-label="Année"]').setValue('2099')
    await wrapper.get('[aria-current="date"]').trigger('keydown', { key: 'ArrowRight' })
    await wrapper.get('button[tabindex="0"][data-date="2099-01-16"]').trigger('keydown', { key: 'ArrowLeft' })
    await wrapper.get('[aria-current="date"]').trigger('click')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(document.activeElement).toBe(time.element)
    expect(time.attributes('aria-describedby')).toBe('startsAt-time-error')
    expect(wrapper.get('#startsAt-time-error').attributes('role')).toBe('alert')
    await time.setValue('15 h 40')
    await calendarTrigger.trigger('click')
    expect(wrapper.get('[role="grid"]').attributes('aria-label')).toBe('janvier 2099')

    i18n.global.locale.value = 'en'
    await nextTick()
    expect(wrapper.get('[role="grid"]').attributes('aria-label')).toBe('January 2099')
    expect(wrapper.get('[role="grid"]').text()).toContain('Sun')
    expect(date.element.value).toBe('January 15, 2099')
    expect(time.element.value).toBe('3:40 p.m.')
    await wrapper.get('[aria-current="date"]').trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('[role="grid"]').exists()).toBe(false)
    expect(document.activeElement).toBe(calendarTrigger.element)
    expect(calendarTrigger.attributes('aria-label')).toContain('January 15, 2099')
    assignMock.mockRejectedValueOnce(new ApiError('network'))
    await wrapper.get('input[value="7"]').setValue(true)
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(assignMock).toHaveBeenCalledWith('request-1', {
      subcontractorId: 7,
      startsAt: new Date(2099, 0, 15, 15, 40).toISOString(),
    }, 'owner-token', 'en')
    wrapper.unmount()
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
