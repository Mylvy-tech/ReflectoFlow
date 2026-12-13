import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount, type VueWrapper } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import QuoteRequestView from '../QuoteRequestView.vue'

const address = {
  street: '255 Rue Quesnel',
  city: 'Montréal',
  province: 'QC',
  postalCode: 'H3J 1G5',
  formatted: '255 Rue Quesnel, Montréal',
}

describe('Quote request address autocomplete', () => {
  const fetchMock = vi.fn<typeof fetch>()
  let page: VueWrapper
  const street = () => page.get<HTMLInputElement>('#field-street')
  const press = (key: string) => street().trigger('keydown', { key })

  async function search(query: string) {
    await street().setValue(query)
    await vi.advanceTimersByTimeAsync(300)
  }

  beforeEach(() => {
    vi.useFakeTimers()
    vi.stubGlobal('fetch', fetchMock.mockReset())
    const i18n = createI18n({ legacy: false, locale: 'fr', messages: { en, fr } })
    page = mount(QuoteRequestView, { global: { plugins: [i18n] } })
  })

  afterEach(() => {
    page.unmount()
    vi.unstubAllGlobals()
    vi.useRealTimers()
  })

  it('debounces edits and sends only the trimmed, encoded query without credentials', async () => {
    fetchMock.mockResolvedValueOnce(Response.json([address, { formatted: null }]))
    await street().setValue('255')
    await vi.advanceTimersByTimeAsync(200)
    await street().setValue('  255 É & Q  ')
    await vi.advanceTimersByTimeAsync(299)
    expect(fetchMock).not.toHaveBeenCalled()
    await vi.advanceTimersByTimeAsync(1)

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringMatching(/\/api\/addresses\/autocomplete\?text=255\+%C3%89\+%26\+Q&lang=fr$/),
      { method: 'GET', cache: 'no-store', headers: { 'Accept-Language': 'fr' } },
    )
    expect(page.findAll('[role="option"]')).toHaveLength(1)
    expect(page.get('[role="option"]').text()).toBe(address.formatted)
  })

  it('only searches for 3 to 200 characters after trimming', async () => {
    fetchMock.mockImplementation(async () => Response.json([]))
    await search(' 12 ')
    await search('a'.repeat(201))
    expect(fetchMock).not.toHaveBeenCalled()
    await search('255')
    await search('a'.repeat(200))
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('wraps keyboard navigation and fills all address fields on Enter', async () => {
    fetchMock.mockResolvedValueOnce(Response.json([address, { formatted: 'Other' }]))
    await press('ArrowDown')
    await search('255')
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
    fetchMock.mockResolvedValueOnce(Response.json([{ formatted: '255 Main', province: 'NY' }]))
    await search('255 Main')
    await page.get('[role="option"]').trigger('click')
    expect(street().element.value).toBe('255 Main')
    for (const field of ['city', 'province', 'postalCode']) {
      expect(page.get<HTMLInputElement>(`#field-${field}`).element.value).toBe('')
    }
  })

  it('dismisses the list with Escape and cancels pending searches on unmount', async () => {
    fetchMock.mockResolvedValueOnce(Response.json([address]))
    await search('255')
    await press('ArrowDown')
    await press('Escape')
    expect(page.find('[role="listbox"]').exists()).toBe(false)
    expect(street().element.value).toBe('255')
    await street().setValue('255 Q')
    page.unmount()
    await vi.advanceTimersByTimeAsync(300)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('allows manual input after a failure and clears the warning on the next edit', async () => {
    fetchMock.mockRejectedValueOnce(new Error('offline'))
    await search('255')
    expect(page.get('.address-error').text()).toBe(fr.form.addressAutocomplete.error)
    await street().setValue('255 Main')
    expect(page.find('.address-error').exists()).toBe(false)
    expect(street().element.value).toBe('255 Main')
  })

  it('ignores both late results and late errors while the newest search loads', async () => {
    const delay = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms))
    fetchMock
      .mockImplementationOnce(async () => {
        await delay(700)
        return Response.json([{ formatted: 'Stale' }])
      })
      .mockImplementationOnce(async () => {
        await delay(400)
        throw new Error('offline')
      })
      .mockImplementationOnce(async () => {
        await delay(200)
        return Response.json([address])
      })
    await search('255')
    await search('255 Q')
    await search('255 Qu')
    // Searches start 300 ms apart. Both older responses arrive 100 ms into the last one.
    await vi.advanceTimersByTimeAsync(100)
    expect(page.find('[role="option"]').exists()).toBe(false)
    expect(page.find('.address-error').exists()).toBe(false)
    expect(page.get('.address-loading').text()).toBe(fr.form.addressAutocomplete.loading)
    await vi.advanceTimersByTimeAsync(100)
    expect(page.get('[role="option"]').text()).toBe(address.formatted)
    expect(page.find('.address-loading').exists()).toBe(false)
  })
})
