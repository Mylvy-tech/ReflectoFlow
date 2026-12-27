import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import { beforeEach, expect, it, vi } from 'vitest'
import MyRequestsView from '../MyRequestsView.vue'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import { ApiError } from '@/services/api'
import { getMyRequests } from '@/services/clientRequestService'
import type { ClientRequest } from '@/types/clientRequest'

// US-11 (RFS-27): the API is replaced, each test chooses what it answers
vi.mock('@/services/clientRequestService', () => ({ getMyRequests: vi.fn<typeof getMyRequests>() }))
const getMock = vi.mocked(getMyRequests)

const REQUEST: ClientRequest = {
  quoteRequestId: 'request-1',
  requestedAt: '2026-12-20T15:00:00Z',
  projectType: 'OFFICE',
  status: 'SUBMITTED',
}

async function mountPage(locale: 'fr' | 'en') {
  const session: AccountSession = {
    account: ref(null),
    getToken: async () => 'client-token',
    signOut: async () => {},
  }
  const page = mount(MyRequestsView, {
    global: {
      plugins: [createI18n({ legacy: false, locale, messages: { fr, en } })],
      stubs: { RouterLink: RouterLinkStub },
      provide: { [accountSessionKey as symbol]: session },
    },
  })
  await flushPromises()
  return page
}

beforeEach(() => getMock.mockReset())

// AC 1. Fails if a request, its date, its status or its reference is missing or not translated
it.each([
  ['fr', ['Mes demandes', 'Bureau', 'Reçue', 'Envoyée le 20 décembre 2026', 'request-1']],
  ['en', ['My requests', 'Office', 'Received', 'Sent on December 20, 2026', 'request-1']],
] as const)('shows each request in %s', async (locale, texts) => {
  getMock.mockResolvedValue([REQUEST, { ...REQUEST, quoteRequestId: 'request-2' }])

  const page = await mountPage(locale)

  expect(getMock).toHaveBeenCalledWith('client-token', locale)
  expect(page.findAll('[data-test="my-request"]')).toHaveLength(2)
  for (const text of texts) expect(page.text()).toContain(text)
})

// Fails if a Client without a request sees an empty page
it('offers to request a quote when there is no request', async () => {
  getMock.mockResolvedValue([])

  const page = await mountPage('en')

  expect(page.get('[data-test="my-requests-empty"]').text()).toContain('You have no request linked to this email yet.')
  expect(page.getComponent(RouterLinkStub).props('to')).toEqual({ name: 'quote-request' })
})

// Fails if a problem looks like "no request", or if "Try again" does not load the list
it('shows an error and can try again', async () => {
  getMock.mockRejectedValueOnce(new ApiError('server')).mockResolvedValueOnce([REQUEST])

  const page = await mountPage('en')
  expect(page.find('[data-test="my-requests-error"]').exists()).toBe(true)
  expect(page.find('[data-test="my-requests-empty"]').exists()).toBe(false)

  await page.get('[data-test="my-requests-retry"]').trigger('click')
  await flushPromises()
  expect(page.findAll('[data-test="my-request"]')).toHaveLength(1)
})
