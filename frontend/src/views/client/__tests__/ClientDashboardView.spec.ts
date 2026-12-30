import { afterEach, expect, it, vi } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import ClientDashboardView from '../ClientDashboardView.vue'

const empty = { timeZone: 'America/Toronto', upcoming: [], toSchedule: [], past: [] }
const visit = { quoteId: 56, street: '123 Rue Principale', city: 'Chambly', startsAt: null, endsAt: null }

async function openDashboard(response: Response, locale = 'en') {
  const api = vi.fn<typeof fetch>().mockResolvedValueOnce(response)
  vi.stubGlobal('fetch', api)
  const page = mount(ClientDashboardView, {
    global: {
      plugins: [createI18n({ legacy: false, locale, messages: { en, fr } })],
      stubs: { RouterLink: RouterLinkStub },
      provide: { [accountSessionKey as symbol]: { getToken: async () => 'client-token' } },
    },
  })
  await flushPromises()
  return { api, page }
}

afterEach(() => vi.unstubAllGlobals())

it('loads only the signed-in client’s appointments and shows the empty state in French', async () => {
  const { page, api } = await openDashboard(Response.json(empty), 'fr')
  expect(api.mock.calls[0]?.[0]).toMatch(/\/api\/client\/appointments$/)
  expect(api.mock.calls[0]?.[1]).toMatchObject({
    method: 'GET', headers: { Authorization: 'Bearer client-token' },
  })
  expect(page.get('h1').text()).toBe('Mes rendez-vous')
  expect(page.get('[role=status]').text()).toContain('Aucun rendez-vous')
  expect(page.find('section').exists()).toBe(false)
})

it('shows local times and addresses, with scheduling only for visits awaiting a date', async () => {
  const { page } = await openDashboard(Response.json({
    ...empty,
    upcoming: [{ ...visit, quoteId: 55, startsAt: '2030-02-01T13:00:00Z', endsAt: '2030-02-01T17:00:00Z' }],
    toSchedule: [visit],
    past: [{ ...visit, quoteId: 54, startsAt: '2025-01-31T18:00:00Z', endsAt: '2025-01-31T22:00:00Z' }],
  }))
  expect(page.get('.upcoming').text()).toContain('February 1, 2030')
  expect(page.get('.upcoming').text()).toContain('8:00')
  expect(page.get('.upcoming').text()).toContain('123 Rue Principale, Chambly')
  expect(page.get('.past').text()).toContain('January 31, 2025')
  const links = page.findAllComponents(RouterLinkStub)
  expect(links.map(link => link.text())).toEqual(['View details', 'Choose a date', 'View details'])
  expect(links.map(link => link.props('to'))).toEqual([55, 56, 54].map(quoteId => ({
    name: 'client-schedule', params: { quoteId }, query: { from: 'appointments' },
  })))
})

it('offers a retry after a failed lookup and only shows populated sections', async () => {
  const { page, api } = await openDashboard(new Response(null, { status: 503 }))
  expect(page.get('[role=alert]').text()).toContain('couldn’t load')
  api.mockResolvedValueOnce(Response.json({ ...empty, toSchedule: [visit] }))
  await page.get('button').trigger('click')
  await flushPromises()
  expect(page.find('[role=alert]').exists()).toBe(false)
  expect(page.findAll('section')).toHaveLength(1)
  expect(page.get('h2').text()).toContain('Ready to schedule')
})
