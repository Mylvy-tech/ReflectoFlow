import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub, type VueWrapper } from '@vue/test-utils'
import { ref, shallowRef } from 'vue'
import { createI18n } from 'vue-i18n'
import { createMemoryHistory, createRouter } from 'vue-router'

import AddSubcontractorView from '../AddSubcontractorView.vue'
import { subcontractorConfirmationKey } from '../subcontractorConfirmation'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import { ApiError } from '@/services/api'
import { createSubcontractor } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'

// The API is replaced: each test chooses what it answers
vi.mock('@/services/subcontractorService', () => ({
  createSubcontractor: vi.fn<typeof createSubcontractor>(),
}))
const createMock = vi.mocked(createSubcontractor)

const SAVED: SavedSubcontractor = {
  id: 12,
  fullName: 'Jean Roy',
  email: 'jean@example.com',
  phone: '5145551234',
  status: 'ACTIVE',
  invitationStatus: 'SENT',
  accountLinked: false,
}

let wrapper: VueWrapper | undefined

async function mountPage() {
  // A small router with only the record page, to check where the form goes after saving
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/new', name: 'owner-add-subcontractor', component: AddSubcontractorView },
      { path: '/record/:id', name: 'owner-subcontractor-record', component: { template: '<p />' } },
    ],
  })
  await router.push('/new')
  const session: AccountSession = {
    account: ref(null),
    getToken: async () => 'owner-token',
    signOut: async () => {},
  }
  const i18n = createI18n({ legacy: false, locale: 'en', messages: { fr, en } })
  wrapper = mount(AddSubcontractorView, {
    attachTo: document.body, // the page moves the focus, which only works in the document
    global: {
      plugins: [i18n, router],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: session,
        [subcontractorConfirmationKey as symbol]: shallowRef(null),
      },
    },
  })
  return { page: wrapper, router }
}

async function fill(page: VueWrapper, fullName: string, email: string, phone: string) {
  await page.get('#fullName').setValue(fullName)
  await page.get('#email').setValue(email)
  await page.get('#phone').setValue(phone)
}

async function submit(page: VueWrapper) {
  await page.get('form').trigger('submit')
  await flushPromises() // wait for the API answer
}

describe('AddSubcontractorView', () => {
  beforeEach(() => {
    createMock.mockReset()
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  // Fails if invalid details reach the API, a message is missing, or the focus is not moved
  it('shows a message for each invalid field, focuses the first one and sends nothing', async () => {
    const { page } = await mountPage()
    await fill(page, '', 'jean@', '514')

    await submit(page)

    expect(createMock).not.toHaveBeenCalled()
    expect(page.get('#fullName-error').text()).toBe(en.subcontractor.fullName.required)
    expect(page.get('#email-error').text()).toBe(en.subcontractor.email.invalid)
    expect(page.get('#phone-error').text()).toBe(en.subcontractor.phone.invalid)
    expect(page.get('#email').attributes('aria-describedby')).toBe('email-error')
    expect(document.activeElement?.id).toBe('fullName')
  })

  // Fails if the details are not cleaned before saving, or the page does not open the new record
  it('saves the cleaned contact with the Owner token and opens the new record', async () => {
    createMock.mockResolvedValue(SAVED)
    const { page, router } = await mountPage()
    await fill(page, '  Jean Roy ', ' Jean@Example.com ', '(514) 555-1234')

    await submit(page)

    expect(createMock).toHaveBeenCalledWith(
      { fullName: 'Jean Roy', email: 'jean@example.com', phone: '5145551234' },
      'owner-token',
      'en',
    )
    expect(router.currentRoute.value.name).toBe('owner-subcontractor-record')
    expect(router.currentRoute.value.params.id).toBe('12')
  })

  // Fails if the API's "email already used" answer is not shown next to the email
  it('shows the API message next to the field it names', async () => {
    createMock.mockRejectedValue(
      new ApiError('validation', [
        { field: 'email', message: 'Duplicate', code: 'subcontractor.email.duplicate' },
      ]),
    )
    const { page } = await mountPage()
    await fill(page, 'Jean Roy', 'jean@example.com', '5145551234')

    await submit(page)

    expect(page.get('#email-error').text()).toBe(en.subcontractor.email.duplicate)
    expect(page.find('[role="alert"].owner-request-error').exists()).toBe(false)
    expect(document.activeElement?.id).toBe('email')
  })

  // Fails if a failure gives no message or the wrong one, or the typed details are lost
  it.each([
    [new ApiError('permission'), en.owner.add.permissionError],
    [new ApiError('network'), en.owner.add.networkError],
    [new ApiError('server', [], 'subcontractor.email.checkUnavailable'), en.subcontractor.email.checkUnavailable],
    [new ApiError('server'), en.owner.add.saveError],
  ])('shows the right message when saving fails (%#)', async (error, message) => {
    createMock.mockRejectedValue(error)
    const { page } = await mountPage()
    await fill(page, 'Jean Roy', 'jean@example.com', '5145551234')

    await submit(page)

    expect(page.get('.owner-request-error').text()).toBe(message)
    expect((page.get('#email').element as HTMLInputElement).value).toBe('jean@example.com')
    expect(page.get('button[type="submit"]').attributes('disabled')).toBeUndefined()
  })

  // Fails if a second click while saving adds the Subcontractor twice
  it('saves only once when the form is sent twice quickly', async () => {
    createMock.mockReturnValue(new Promise(() => {})) // the API never answers
    const { page } = await mountPage()
    await fill(page, 'Jean Roy', 'jean@example.com', '5145551234')

    await page.get('form').trigger('submit')
    await flushPromises()
    await page.get('form').trigger('submit')
    await flushPromises()

    expect(createMock).toHaveBeenCalledTimes(1)
    expect(page.get('button[type="submit"]').text()).toBe(en.owner.add.saving)
  })
})

// US-66: the add Subcontractor form uses the shared form layout
describe('form layout', () => {
  it('shows the title above the card and the form inside the card', async () => {
    const { page } = await mountPage()

    const card = page.get('[data-test="form-page-card"]')
    expect(card.find('form').exists()).toBe(true)
    expect(card.find('h1').exists()).toBe(false)
    expect(page.get('[data-test="form-page"] h1').text()).toBe(en.owner.add.title)
  })
})
