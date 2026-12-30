import { nextTick, ref } from 'vue'
import type { AddressResponse } from '@/types/addressResponse'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub, type VueWrapper } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'

import QuoteRequestView from '../QuoteRequestView.vue'
import { accountSessionKey, type Account } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { ApiError, createQuoteRequest } from '@/services/quoteRequestService'
import type { QuoteRequestResponse } from '@/types/quoteRequest'

// The API is replaced: each test chooses what it answers.
// ApiError stays the real class, so the page can recognise it.
vi.mock('@/services/quoteRequestService', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/services/quoteRequestService')>()),
  createQuoteRequest: vi.fn<typeof createQuoteRequest>(),
}))
const suggestions = ref<AddressResponse[]>([])
const isLoading = ref(false)
const hasError = ref(false)
const searchAddress = vi.fn<(text: string, lang: string) => void>()
vi.mock('@/composables/useAddressAutocomplete', () => ({
  useAddressAutocomplete: () => ({
    suggestions,
    isLoading,
    hasError,
    searchAddress,
    clearSuggestions: () => {
      suggestions.value = []
    },
  }),
}))

const createQuoteRequestMock = vi.mocked(createQuoteRequest)

let wrapper: VueWrapper | undefined

function mountPage(language: 'fr' | 'en' = 'en', account: Account | null = null) {
  const i18n = createI18n({ legacy: false, locale: language, messages: { fr, en } })
  // attachTo: the page puts the focus on fields, which only works in the document
  wrapper = mount(QuoteRequestView, {
    global: {
      plugins: [i18n],
      stubs: { RouterLink: RouterLinkStub },
      provide: {
        [accountSessionKey as symbol]: {
          account: ref(account), getToken: async () => null, signOut: async () => {},
        },
      },
    },
    attachTo: document.body,
  })
  return wrapper
}

// Fills every required field with valid values
async function fillValidForm(page: VueWrapper) {
  await page.get('#field-name').setValue('  Jean Roy  ')
  await page.get('#field-email').setValue('jean@example.com')
  await page.get('#field-phone').setValue('514-555-1234')
  await page.get('#field-street').setValue('12 rue Principale')
  await page.get('#field-city').setValue('Longueuil')
  await page.get('#field-province').setValue('QC')
  await page.get('#field-postalCode').setValue('j3l 1a1')
  await page.get('#field-projectType').setValue('OFFICE')
  await page.get('#field-requestedWindowCount').setValue('6')
}

async function submit(page: VueWrapper) {
  await page.get('form').trigger('submit')
  await flushPromises() // wait for the API answer
}

function errorText(page: VueWrapper, field: string) {
  const error = page.find(`#field-${field}-error`)
  return error.exists() ? error.text() : ''
}

const address = {
  street: '255 Rue Quesnel',
  city: 'Montréal',
  province: 'QC',
  postalCode: 'H3J 1G5',
  formatted: '255 Rue Quesnel, Montréal',
}

describe('QuoteRequestView', () => {
  beforeEach(() => {
    createQuoteRequestMock.mockReset()
    suggestions.value = []
    isLoading.value = false
    hasError.value = false
    searchAddress.mockClear()
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  // AC 4. Fails if an empty form is sent to the API, a message is missing,
  // or the focus does not go to the first field in error
  it('shows a message next to each empty required field, focuses the first one and sends nothing', async () => {
    const page = mountPage('en')

    await submit(page)

    expect(createQuoteRequestMock).not.toHaveBeenCalled()
    expect(errorText(page, 'name')).toBe('Name is required.')
    expect(errorText(page, 'email')).toBe('Email is required.')
    expect(errorText(page, 'requestedWindowCount')).toBe('Number of windows is required.')
    expect(page.get('#field-name').attributes('aria-invalid')).toBe('true')
    expect(page.get('#field-name').attributes('aria-describedby')).toBe('field-name-error')
    expect(page.get('#field-street-hint').text()).toBe(
      'For address suggestions, enter at least 1 number and 1 letter (e.g., 123 Main Street).',
    )
    expect(page.get('#field-street').attributes('aria-describedby')).toBe(
      'field-street-hint field-street-error',
    )
    expect(document.activeElement?.id).toBe('field-name')
  })

  // AC 5. Fails if a bad email or phone gets through, or if the hint is lost from aria-describedby
  it('shows the expected format when the email or phone is wrong', async () => {
    const page = mountPage('en')
    await fillValidForm(page)
    await page.get('#field-email').setValue('jean@')
    await page.get('#field-phone').setValue('514555')

    await submit(page)

    expect(createQuoteRequestMock).not.toHaveBeenCalled()
    expect(errorText(page, 'email')).toContain('Enter a valid email')
    expect(errorText(page, 'phone')).toContain('exactly 10 digits')
    expect(page.get('#field-phone').attributes('aria-describedby')).toBe(
      'field-phone-hint field-phone-error',
    )
    expect(document.activeElement?.id).toBe('field-email')
  })

  // AC 6. Fails if a message stays after the field is corrected, or other values are lost
  it('removes the message of a field when it is corrected and keeps the other values', async () => {
    const page = mountPage('en')
    await page.get('#field-city').setValue('Longueuil')
    await submit(page)
    expect(errorText(page, 'name')).not.toBe('')

    await page.get('#field-name').setValue('Jean Roy')

    expect(errorText(page, 'name')).toBe('')
    expect(errorText(page, 'email')).toBe('Email is required.') // the other messages stay
    expect((page.get('#field-city').element as HTMLInputElement).value).toBe('Longueuil')
  })

  // AC 2. Fails if the data is not cleaned before sending, the language is not sent,
  // or the confirmation and reference are not shown
  it('sends the cleaned request in the page language and shows the confirmation with the reference', async () => {
    createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
    const page = mountPage('en')
    await fillValidForm(page)

    await submit(page)

    expect(createQuoteRequestMock).toHaveBeenCalledTimes(1)
    expect(createQuoteRequestMock).toHaveBeenCalledWith(
      {
        name: 'Jean Roy',
        email: 'jean@example.com',
        phone: '5145551234',
        street: '12 rue Principale',
        city: 'Longueuil',
        province: 'QC',
        postalCode: 'J3L 1A1',
        projectType: 'OFFICE',
        requestedWindowCount: 6,
      },
      'en',
    )
    expect(page.find('form').exists()).toBe(false)
    expect(page.get('h1').text()).toBe('Thank you, your request was sent')
    expect(page.get('[data-test="reference"]').text()).toBe('abc-123')
    expect(page.find('[data-test="tracking-email-notice"]').exists()).toBe(true) // US-27
    expect(document.activeElement?.id).toBe('confirmation-title')
  })

  // US-11: fails if a guest is not invited, if the email of the request is lost,
  // or if a Client who is already signed in is asked to create an account
  it('invites only a guest to create an account, with the email of the request', async () => {
    createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'request-1' } as QuoteRequestResponse)
    const guest = mountPage()
    await fillValidForm(guest)
    await submit(guest)

    const link = guest.findAllComponents(RouterLinkStub)
      .find((item) => item.attributes('data-test') === 'create-account')
    expect(link?.props('to')).toEqual({ name: 'sign-up', state: { email: 'jean@example.com' } })
    guest.unmount()

    const client = mountPage('en', { role: 'CLIENT', name: 'Jean Roy' })
    await fillValidForm(client)
    await submit(client)
    expect(client.find('[data-test="reference"]').exists()).toBe(true)
    expect(client.find('[data-test="create-account-invite"]').exists()).toBe(false)
  })

  // US-63: on a phone the confirmation must not stay above the screen
  it('scrolls the confirmation title into view after sending', async () => {
    const scrollIntoView = vi.fn<(options?: ScrollIntoViewOptions) => void>()
    Element.prototype.scrollIntoView = scrollIntoView
    try {
      createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
      const page = mountPage('en')
      await fillValidForm(page)

      await submit(page)

      expect(scrollIntoView).toHaveBeenCalledWith({ block: 'start' })
      expect(scrollIntoView.mock.contexts[0]).toBe(page.get('#confirmation-title').element)
    } finally {
      // jsdom has no scrollIntoView: remove it again so other tests see the real jsdom
      delete (Element.prototype as Partial<Element>).scrollIntoView
    }
  })

  // Fails if a filled optional field is dropped from the request
  it('sends the optional fields when they are filled in', async () => {
    createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
    const page = mountPage('en')
    await fillValidForm(page)
    await page.get('#field-mainObjective').setValue('HEAT')
    await page.get('#field-privacyImportance').setValue('4')
    await page.get('#field-desiredFilm').setValue(' 3M Night Vision ')
    await page.get('#field-projectDescription').setValue('South windows')

    await submit(page)

    expect(createQuoteRequestMock.mock.calls[0]![0]).toMatchObject({
      mainObjective: 'HEAT',
      privacyImportance: 4,
      desiredFilm: '3M Night Vision',
      projectDescription: 'South windows',
    })
  })

  // Fails if the French page sends "en", or shows English texts
  it('works in French and sends "fr" as the language', async () => {
    createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
    const page = mountPage('fr')
    await submit(page)
    expect(errorText(page, 'name')).toBe(fr.validation.name.required)

    await fillValidForm(page)
    await submit(page)

    expect(createQuoteRequestMock.mock.calls[0]![1]).toBe('fr')
    expect(page.get('h1').text()).toBe(fr.confirmation.title)
  })

  // AC 7 (front-end side). Fails if the API's field messages are not shown next to the field
  it('shows the messages the API returns for a field', async () => {
    createQuoteRequestMock.mockRejectedValue(
      new ApiError('validation', [{ field: 'email', message: 'Email already invalid on the server.' }]),
    )
    const page = mountPage('en')
    await fillValidForm(page)

    await submit(page)

    expect(errorText(page, 'email')).toBe('Email already invalid on the server.')
    expect(document.activeElement?.id).toBe('field-email')
    expect(page.find('[data-test="general-error"]').exists()).toBe(false)
  })

  // AC 3. Fails if a failure has no message, the wrong message, or the values are lost
  it.each([
    ['network', 'We could not reach the server. Check your connection and try again.'],
    ['server', 'Your request could not be saved. Please try again.'],
  ] as const)('shows a message and keeps the values when there is a %s error', async (kind, message) => {
    createQuoteRequestMock.mockRejectedValue(new ApiError(kind))
    const page = mountPage('en')
    await fillValidForm(page)

    await submit(page)

    expect(page.get('[data-test="general-error"]').text()).toBe(message)
    expect((page.get('#field-email').element as HTMLInputElement).value).toBe('jean@example.com')
    expect(page.get('[data-test="submit"]').attributes('disabled')).toBeUndefined() // can retry
  })

  // Fails if the API's field list names no known field and the page shows nothing
  it('shows the general message when the API names no field of the form', async () => {
    createQuoteRequestMock.mockRejectedValue(
      new ApiError('validation', [{ field: 'unknown', message: 'Bad' }]),
    )
    const page = mountPage('en')
    await fillValidForm(page)

    await submit(page)

    expect(page.get('[data-test="general-error"]').text()).toBe(en.errors.server)
  })

  // AC 3 "nothing saved twice". Fails if a second click sends a second request
  it('disables the button while sending and sends the request only once', async () => {
    let answer: (value: QuoteRequestResponse) => void = () => {}
    createQuoteRequestMock.mockReturnValue(new Promise((resolve) => (answer = resolve)))
    const page = mountPage('en')
    await fillValidForm(page)

    await page.get('form').trigger('submit')
    await page.get('form').trigger('submit')

    const button = page.get('[data-test="submit"]')
    expect(button.attributes('disabled')).toBeDefined()
    expect(button.text()).toBe('Sending...')
    expect(createQuoteRequestMock).toHaveBeenCalledTimes(1)

    answer({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
    await flushPromises()
    expect(page.get('[data-test="reference"]').text()).toBe('abc-123')
  })

  // Fails if "Send another request" keeps the old values
  it('starts a new empty form after "Send another request"', async () => {
    createQuoteRequestMock.mockResolvedValue({ quoteRequestId: 'abc-123', status: 'SUBMITTED', requestedAt: '2026-12-04T15:00:00Z' })
    const page = mountPage('en')
    await fillValidForm(page)
    await submit(page)

    await page.get('[data-test="new-request"]').trigger('click')

    expect(page.find('form').exists()).toBe(true)
    expect((page.get('#field-name').element as HTMLInputElement).value).toBe('')
    expect((page.get('#field-email').element as HTMLInputElement).value).toBe('')
  })

  describe('address autocomplete', () => {
    let page: VueWrapper
    const street = () => page.get<HTMLInputElement>('#field-street')
    const press = (key: string) => street().trigger('keydown', { key })

    beforeEach(() => {
      page = mountPage('fr')
    })

    it('passes the query and locale to autocomplete and shows loading and failure messages', async () => {
      await street().setValue('255')
      expect(searchAddress).toHaveBeenCalledWith('255', 'fr')
      isLoading.value = true
      await nextTick()
      expect(page.get('.address-loading').text()).toBe(fr.form.addressAutocomplete.loading)
      isLoading.value = false
      hasError.value = true
      await nextTick()
      expect(page.find('.address-loading').exists()).toBe(false)
      expect(page.get('.address-error').text()).toBe(fr.form.addressAutocomplete.error)
      await street().setValue('255 Main')
      expect(street().element.value).toBe('255 Main')
    })

    it('wraps keyboard navigation and fills all address fields on Enter', async () => {
      await press('ArrowDown')
      suggestions.value = [address, { ...address, formatted: 'Other' }]
      await street().setValue('255')
      expect(page.get('#address-suggestion-0').text()).toBe(address.formatted)
      expect(street().attributes('aria-expanded')).toBe('true')
      await press('Enter')
      expect(street().element.value).toBe('255')
      await press('ArrowUp')
      expect(street().attributes('aria-activedescendant')).toBe('address-suggestion-1')
      await press('ArrowDown')
      expect(page.get('#address-suggestion-0').attributes('aria-selected')).toBe('true')
      await press('ArrowDown')
      await press('ArrowUp')
      await press('Enter')
      expect(street().element.value).toBe(address.street)
      expect(page.get<HTMLInputElement>('#field-city').element.value).toBe(address.city)
      expect(page.get<HTMLSelectElement>('#field-province').element.value).toBe('QC')
      expect(page.get<HTMLInputElement>('#field-postalCode').element.value).toBe(address.postalCode)
      expect(street().attributes('aria-expanded')).toBe('false')
      expect(street().attributes('aria-activedescendant')).toBeUndefined()
    })

    it('keeps typed street and clears stale details when clicking an incomplete suggestion', async () => {
      await page.get('#field-city').setValue('Toronto')
      await page.get('#field-province').setValue('ON')
      await page.get('#field-postalCode').setValue('M5V 1A1')
      suggestions.value = [{ street: null, city: null, postalCode: null, formatted: '255 Main', province: 'NY' }]
      await street().setValue('255 Main')
      await page.get('[role="option"]').trigger('click')
      expect(street().element.value).toBe('255 Main')
      for (const field of ['city', 'province', 'postalCode']) {
        expect(page.get<HTMLInputElement>(`#field-${field}`).element.value).toBe('')
      }
    })

    it('dismisses the list with Escape without changing the input', async () => {
      suggestions.value = [address]
      await street().setValue('255')
      await press('ArrowDown')
      await press('Escape')
      expect(page.find('[role="listbox"]').exists()).toBe(false)
      expect(street().element.value).toBe('255')
    })
  })
})

// US-63: a Visitor on the form can go back to the home page
describe('back to the home page', () => {
  it('links to the home page, in the page language', () => {
    const french = mountPage('fr')
    // The page has one link: the way back home
    const link = french.getComponent(RouterLinkStub)

    expect(link.props('to')).toBe('/')
    expect(link.text()).toContain('Retour à l’accueil')

    french.unmount()
    expect(mountPage('en').get('[data-test="back-home"]').text()).toContain('Back to home')
  })
})

// US-66: the quote form uses the shared form layout
describe('form layout', () => {
  it('shows the title above the card and the form inside the card', () => {
    const page = mountPage('fr')

    const card = page.get('[data-test="form-page-card"]')
    expect(card.find('form').exists()).toBe(true)
    expect(card.find('h1').exists()).toBe(false)
    expect(page.get('[data-test="form-page"] h1').text()).toBe(fr.form.title)
  })
})
