import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import { accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import QuoteReview from '../QuoteReview.vue'

function response(status: string, emailFailed = false) {
  return Response.json({
    emailFailed,
    details: {
      quoteId: 42, status, labourHours: 2, hourlyRate: 30, labourAmount: 60, gstRate: 0.05, qstRate: 0.09975,
      materialAmount: 40, subtotal: 100, gstAmount: 5, qstAmount: 9.98, totalAmount: 114.98,
    },
    lines: [{ filmType: 'SOLAR', areaSqm: 4, pricePerSqm: 10, lineTotal: 40 }],
    expiresAt: status === 'SENT' ? '2099-05-01T12:00:00Z' : null,
  })
}

async function open() {
  i18n.global.locale.value = 'en'
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValueOnce(response('DRAFT'))
  vi.stubGlobal('fetch', fetchMock)
  const wrapper = mount(QuoteReview, {
    props: { quoteId: 42, client: 'Marie' },
    global: {
      plugins: [i18n],
      provide: { [accountSessionKey]: { getToken: async () => 'token' } },
    },
  })
  await wrapper.get('button').trigger('click')
  await flushPromises()
  expect(fetchMock).toHaveBeenCalledWith(expect.stringMatching(/\/api\/quotes\/42$/),
    expect.objectContaining({ method: 'GET', headers: expect.objectContaining({ Authorization: 'Bearer token' }) }))
  expect(wrapper.text()).toContain('Solar')
  expect(wrapper.text()).toContain('114.98')
  expect(wrapper.text()).toContain('GST')
  expect(wrapper.text()).toContain('QST')
  expect(wrapper.find('input').exists()).toBe(false)
  expect(wrapper.findAll('button')).toHaveLength(1)
  await wrapper.get('button:last-child').trigger('click')
  expect(wrapper.text()).toContain('Marie')
  return { wrapper, fetchMock }
}

afterEach(() => {
  vi.unstubAllGlobals()
  i18n.global.locale.value = 'fr'
})

it('translates quote details and confirmation when switching to French', async () => {
  const { wrapper } = await open()
  i18n.global.locale.value = 'fr'
  await flushPromises()
  for (const label of ['Soumission nº 42', 'Protection solaire', 'TPS', 'TVQ', '114,98', 'Confirmer et envoyer']) {
    expect(wrapper.text()).toContain(label)
  }
})

it('warns about failed email without allowing a second send', async () => {
  const { wrapper, fetchMock } = await open()
  fetchMock.mockResolvedValueOnce(response('SENT', true))
  await wrapper.get('button:last-child').trigger('click')
  await flushPromises()
  expect(wrapper.get('[role=alert]').text()).toContain('email could not be delivered')
  expect(wrapper.emitted('sent')).toEqual([[42]])
  expect(wrapper.find('button').exists()).toBe(false)
  i18n.global.locale.value = 'fr'
  await flushPromises()
  expect(wrapper.get('[role=alert]').text()).toContain('courriel')
})

it('allows cancellation and sends only once after confirmation', async () => {
  const { wrapper, fetchMock } = await open()
  await wrapper.get('button').trigger('click')
  expect(fetchMock).toHaveBeenCalledTimes(1)
  await wrapper.get('button:last-child').trigger('click')
  fetchMock.mockResolvedValueOnce(response('SENT'))
  const confirm = wrapper.get('button:last-child')
  await Promise.all([confirm.trigger('click'), confirm.trigger('click')])
  await flushPromises()
  expect(fetchMock).toHaveBeenCalledTimes(2)
  expect(fetchMock).toHaveBeenLastCalledWith(expect.stringContaining('/api/quotes/42/send'),
    expect.objectContaining({ method: 'POST' }))
  expect(wrapper.text()).toContain('Quote #42 sent')
  expect(wrapper.emitted('sent')).toEqual([[42]])
  expect(wrapper.text()).toContain('2099')
  expect(wrapper.find('button').exists()).toBe(false)
})

it('distinguishes an already sent quote from a new send in both languages', async () => {
  const { wrapper, fetchMock } = await open()
  fetchMock.mockResolvedValueOnce(Response.json({ ...await response('SENT').json(), alreadySent: true }))
  await wrapper.get('button:last-child').trigger('click')
  await flushPromises()
  expect(wrapper.text()).toContain('Quote #42 has already been sent.')
  expect(wrapper.text()).toContain('2099')
  expect(wrapper.find('button').exists()).toBe(false)
  i18n.global.locale.value = 'fr'
  await flushPromises()
  expect(wrapper.text()).toContain('La soumission nº 42 a déjà été envoyée.')
})

it('checks the latest status automatically after a lost send response', async () => {
  const { wrapper, fetchMock } = await open()
  fetchMock.mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce(response('SENT'))
  await wrapper.get('button:last-child').trigger('click')
  await flushPromises()
  expect(fetchMock).toHaveBeenLastCalledWith(expect.stringMatching(/\/api\/quotes\/42$/),
    expect.objectContaining({ method: 'GET' }))
  expect(wrapper.text()).toContain('Quote #42 has already been sent.')
  expect(wrapper.find('button').exists()).toBe(false)
})

it('keeps the draft visible when the server confirms rollback after a 500', async () => {
  const { wrapper, fetchMock } = await open()
  fetchMock.mockResolvedValueOnce(new Response(null, { status: 500 })).mockResolvedValueOnce(response('DRAFT'))
  await wrapper.get('button:last-child').trigger('click')
  await flushPromises()
  expect(wrapper.get('[role=alert]').text()).toContain('still a draft')
  expect(wrapper.emitted('sent')).toBeUndefined()
  expect(wrapper.text()).toContain('114.98')
  expect(wrapper.get('button').text()).toBe('Send to client')
  expect(fetchMock).toHaveBeenCalledTimes(3)
})

it('keeps the failure message if the status check fails too', async () => {
  const { wrapper, fetchMock } = await open()
  fetchMock.mockRejectedValue(new Error('offline'))
  await wrapper.get('button:last-child').trigger('click')
  await flushPromises()
  expect(wrapper.get('[role=alert]').text()).toContain('could not be confirmed')
  expect(wrapper.text()).not.toContain('already been sent')
})
