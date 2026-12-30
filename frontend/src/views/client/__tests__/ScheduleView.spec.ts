import { afterEach, expect, it, vi } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import ScheduleView from '../ScheduleView.vue'

const replace = vi.hoisted(() => vi.fn<() => void>())
vi.mock('vue-router', () => ({ useRouter: () => ({ replace }) }))
const slot = { startsAt: '2030-02-01T13:00:00Z', endsAt: '2030-02-01T17:00:00Z' }
const nine = { startsAt: '2030-02-01T14:00:00Z', endsAt: '2030-02-01T18:00:00Z' }
const calendar = { today: '2030-01-30', timeZone: 'America/Toronto', canSchedule: true, slots: [], booked: null }
const booking = {
  ...slot, type: 'INSTALLATION', status: 'SCHEDULED', appointmentId: 81,
  serviceAddress: { street: '123 Rue Principale', city: 'Chambly', province: 'QC', postalCode: 'J3L 1A1' },
}

async function openPage(result: object = calendar, locale = 'en') {
  const api = vi.fn<typeof fetch>().mockResolvedValueOnce(Response.json(result))
  vi.stubGlobal('fetch', api)
  const page = mount(ScheduleView, {
    props: { quoteId: 56 },
    global: {
      stubs: { RouterLink: RouterLinkStub },
      plugins: [createI18n({ legacy: false, locale, messages: { en, fr } })],
      provide: { [accountSessionKey as symbol]: { getToken: async () => 'client-token' } },
    },
  })
  await flushPromises()
  return { page, api }
}

async function selectTime() {
  const { page, api } = await openPage()
  expect(page.get('[data-date="2030-01-29"]').attributes('disabled')).toBeDefined()
  await page.get('[aria-label="Next month"]').trigger('click')
  api.mockResolvedValueOnce(Response.json({ ...calendar, slots: [slot, nine] }))
  await page.get('[data-date="2030-02-01"]').trigger('click')
  await flushPromises()
  expect(api.mock.calls[1]?.[0]).toContain('/api/client/quotes/56/installation?date=2030-02-01')
  expect(page.get('.slots button').text()).toContain('8:00')
  expect(page.get('[data-test=confirm]').attributes('disabled')).toBeDefined()
  await page.get('.slots button').trigger('click')
  return { page, api }
}

afterEach(() => {
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

it.each([
  ['en', 'Sun', 'Sat'],
  ['fr', 'dim.', 'sam.'],
])('starts the calendar on Sunday and aligns dates in %s', async (locale, sunday, saturday) => {
  const { page } = await openPage(calendar, locale)
  const headings = page.findAll('.days span').map(day => day.text())
  expect(headings).toHaveLength(7)
  expect(headings[0]).toBe(sunday)
  expect(headings[6]).toBe(saturday)

  await page.get('.month button:last-child').trigger('click')
  const column = (day: string) => page.get<HTMLButtonElement>('[data-date="2030-02-' + day + '"]').element.style.gridColumn
  expect(column('02')).toBe('7')
  expect(column('03')).toBe('1')
  expect(column('04')).toBe('2')
})

it('confirms a future window once and shows the saved installation in the business time zone', async () => {
  const { page, api } = await selectTime()
  api.mockResolvedValueOnce(Response.json(booking, { status: 201 }))
  const button = page.get('[data-test=confirm]')
  await Promise.all([button.trigger('click'), button.trigger('click')])
  await flushPromises()
  expect(api).toHaveBeenCalledTimes(3)
  expect(api.mock.calls[2]?.[1]).toMatchObject({
    method: 'POST', body: JSON.stringify({ startsAt: slot.startsAt }),
    headers: { Authorization: 'Bearer client-token' },
  })
  expect(page.get('h1').text()).toBe('Installation scheduled')
  expect(page.get('[role=status]').text()).toContain('Friday, February 1, 2030')
  expect(page.text()).toContain('Appointment #81')
  expect(page.text()).toContain('Window film installation')
  expect(page.text()).toContain('123 Rue Principale')
  expect(page.text()).toContain('Chambly, QC J3L 1A1')
  expect(page.text()).toContain('4 hours')
  expect(page.getComponent(RouterLinkStub).props('to')).toEqual({ name: 'client-quote', params: { quoteId: 56 } })
  expect(page.find('[data-test=confirm]').exists()).toBe(false)
})

it('lets the client change the start from 8 to 9 before confirming', async () => {
  const { page, api } = await selectTime()
  const later = page.get('.slots button:nth-of-type(2)')
  expect(later.text()).toContain('9:00')
  await later.trigger('click')
  api.mockResolvedValueOnce(Response.json({ ...booking, ...nine }, { status: 201 }))
  await page.get('[data-test=confirm]').trigger('click')
  await flushPromises()
  expect(api.mock.calls[2]?.[1]?.body).toBe(JSON.stringify({ startsAt: nine.startsAt }))
  expect(page.get('[role=status]').text()).toContain('9:00')
})

it('shows the quoted duration and the matching time window through confirmation', async () => {
  const quote = { ...calendar, labourHours: 2.5 }
  const window = { ...nine, endsAt: '2030-02-01T16:30:00Z' }
  const { page, api } = await openPage(quote, 'fr')
  expect(page.text()).toMatch(/2,5\s+heures/)
  await page.get('.month button:last-child').trigger('click')
  api.mockResolvedValueOnce(Response.json({ ...quote, slots: [window] }))
  await page.get('[data-date="2030-02-01"]').trigger('click')
  await flushPromises()
  expect(page.get('.slots button').text()).toMatch(/9:00.*11:30/)
  await page.get('.slots button').trigger('click')
  api.mockResolvedValueOnce(Response.json({ ...booking, ...window }, { status: 201 }))
  await page.get('[data-test=confirm]').trigger('click')
  await flushPromises()
  expect(api.mock.calls[2]?.[1]?.body).toBe(JSON.stringify({ startsAt: nine.startsAt }))
  expect(page.get('[role=status]').text()).toMatch(/9:00.*11:30/)
  expect(page.text()).toMatch(/2,5\s+heures/)
})

it.each([
  ['en', /9\.5 hours/, 'Online booking', '9 hours or less', 'We will contact you'],
  ['fr', /9,5\s+heures/, 'réservation en ligne', '9 heures ou moins', 'Nous vous contacterons'],
] as const)('explains the online booking limit and next step in %s', async (locale, duration, booking, limit, contact) => {
  const { page } = await openPage({ ...calendar, canSchedule: false, labourHours: 9.5 }, locale)
  const message = page.get('[role=status]').text()
  expect(message).toMatch(duration)
  expect(message).toContain(booking)
  expect(message).toContain(limit)
  expect(message).toContain(contact)
  expect(page.find('.days').exists()).toBe(false)
  expect(page.find('[data-test=confirm]').exists()).toBe(false)
})

it('warns and refreshes the selected day when a time is no longer available', async () => {
  const { page, api } = await selectTime()
  api.mockResolvedValueOnce(Response.json({ code: 'appointment.unavailable' }, { status: 409 }))
    .mockResolvedValueOnce(Response.json(calendar))
  await page.get('[data-test=confirm]').trigger('click')
  await flushPromises()
  expect(page.get('[role=alert]').text()).toContain('no longer available')
  expect(page.text()).toContain('No times are available')
  expect(page.get('[data-test=confirm]').attributes('disabled')).toBeDefined()
  expect(api.mock.calls[3]?.[0]).toEqual(api.mock.calls[1]?.[0])
})

it('warns when another tab has already scheduled this job', async () => {
  const { page, api } = await selectTime()
  api.mockResolvedValueOnce(Response.json({ code: 'appointment.unavailable' }, { status: 409 }))
    .mockResolvedValueOnce(Response.json({ ...calendar, canSchedule: false, booked: booking }))
  await page.get('[data-test=confirm]').trigger('click')
  await flushPromises()
  expect(page.get('[role=alert]').text()).toContain('already booked')
  expect(page.find('[data-test=confirm]').exists()).toBe(false)
})

it('cancels back to the quote without submitting', async () => {
  const { page, api } = await selectTime()
  await page.get('[data-test=leave]').trigger('click')
  expect(replace).toHaveBeenCalledWith({ name: 'client-quote', params: { quoteId: 56 } })
  expect(api.mock.calls.map(call => call[1]?.method)).toEqual(['GET', 'GET'])
})

it('returns to My appointments when the client cancels from the dashboard', async () => {
  const { page, api } = await selectTime()
  await page.setProps({ fromAppointments: true })
  await page.get('[data-test=leave]').trigger('click')
  expect(replace).toHaveBeenCalledWith({ name: 'client-dashboard' })
  expect(api.mock.calls.map(call => call[1]?.method)).toEqual(['GET', 'GET'])
})

it('ignores a late response after a second day is selected', async () => {
  const { page, api } = await openPage()
  let resolveDay!: (response: Response) => void
  api.mockReturnValueOnce(new Promise(resolve => { resolveDay = resolve }))
    .mockResolvedValueOnce(Response.json(calendar))
  await page.get('[data-date="2030-01-30"]').trigger('click')
  await page.get('[data-date="2030-01-31"]').trigger('click')
  await flushPromises()
  resolveDay(Response.json({ ...calendar, slots: [slot] }))
  await flushPromises()
  expect(page.text()).toContain('January 31')
  expect(page.find('.slots button').exists()).toBe(false)
})

it('does not offer selection without a schedulable job', async () => {
  const { page } = await openPage({ ...calendar, canSchedule: false })
  expect(page.text()).toContain('accepted quote')
  expect(page.find('.days').exists()).toBe(false)
  expect(page.find('[data-test=confirm]').exists()).toBe(false)
})

it('shows a previously saved appointment in French without a second booking form', async () => {
  const { page } = await openPage({ ...calendar, canSchedule: false, booked: booking }, 'fr')
  expect(page.get('h1').text()).toBe('Installation planifiée')
  expect(page.text()).not.toContain('America/Toronto')
  expect(page.text()).toContain('Rendez-vous nº 81')
  expect(page.text()).toMatch(/4\s+heures/)
  expect(page.text()).toContain('Chambly, QC J3L 1A1')
  expect(page.text()).toContain('Voir la soumission nº 56')
  expect(page.find('[data-test=confirm]').exists()).toBe(false)
})
