import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount, type VueWrapper } from '@vue/test-utils'
import { useAddressAutocomplete } from '../useAddressAutocomplete'

describe('useAddressAutocomplete', () => {
  const address = { formatted: '255 Rue Quesnel, Montréal' }
  const fetchMock = vi.fn<typeof fetch>()
  let autocomplete: ReturnType<typeof useAddressAutocomplete>
  let host: VueWrapper | undefined

  function input(query: string) {
    autocomplete.searchAddress(query, 'fr')
  }

  async function search(query: string) {
    input(query)
    await vi.advanceTimersByTimeAsync(300)
  }

  beforeEach(() => {
    vi.useFakeTimers()
    vi.stubGlobal('fetch', fetchMock.mockReset())
    host = mount({
      setup() {
        autocomplete = useAddressAutocomplete()
        return () => null
      },
    })
  })

  afterEach(() => {
    host?.unmount()
    vi.unstubAllGlobals()
    vi.useRealTimers()
  })

  it('debounces edits and sends only the trimmed, encoded query without credentials', async () => {
    fetchMock.mockResolvedValueOnce(Response.json([address, { formatted: null }]))
    input('255')
    await vi.advanceTimersByTimeAsync(200)
    input('  255 É & Q  ')
    await vi.advanceTimersByTimeAsync(299)
    expect(fetchMock).not.toHaveBeenCalled()
    await vi.advanceTimersByTimeAsync(1)

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringMatching(/\/api\/addresses\/autocomplete\?text=255\+%C3%89\+%26\+Q&lang=fr$/),
      { method: 'GET', cache: 'no-store', headers: { 'Accept-Language': 'fr' } },
    )
    expect(autocomplete.suggestions.value).toEqual([address])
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

  it('cancels a pending search on unmount', async () => {
    input('255')
    host?.unmount()
    host = undefined
    await vi.advanceTimersByTimeAsync(300)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it.each([
    ['fr', 'text', 'Saisissez entre 3 et 200 caractères pour rechercher une adresse.'],
    ['en', 'lang', 'Choose French (fr) or English (en).'],
  ])('preserves the %s validation message for %s until the next edit', async (locale, field, message) => {
    fetchMock.mockResolvedValueOnce(Response.json({ errors: [{ field, message }] }, { status: 400 }))
    autocomplete.searchAddress('255', locale)
    await vi.advanceTimersByTimeAsync(300)
    expect(autocomplete.hasError.value).toBe(true)
    expect(autocomplete.validationMessage.value).toBe(message)
    input('25')
    expect(autocomplete.validationMessage.value).toBe('')
  })

  it('clears the error on the next edit after a failed search', async () => {
    fetchMock.mockRejectedValueOnce(new Error('offline'))
    await search('255')
    expect(autocomplete.hasError.value).toBe(true)
    expect(autocomplete.isLoading.value).toBe(false)
    expect(autocomplete.suggestions.value).toEqual([])
    input('255 Main')
    expect(autocomplete.hasError.value).toBe(false)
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
    expect(autocomplete.suggestions.value).toEqual([])
    expect(autocomplete.hasError.value).toBe(false)
    expect(autocomplete.isLoading.value).toBe(true)
    await vi.advanceTimersByTimeAsync(100)
    expect(autocomplete.suggestions.value).toEqual([address])
    expect(autocomplete.isLoading.value).toBe(false)
  })
})
