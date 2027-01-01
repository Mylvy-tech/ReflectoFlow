import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import { RouterView } from 'vue-router'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import router from '@/router'

afterEach(() => {
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

it('opens Projects from the Owner dashboard and switches between awaiting and scheduled jobs', async () => {
  const scheduled = {
    projectId: 20,
    clientName: 'Jordan Roy',
    serviceAddress: { street: '22 Park', city: 'Montreal', province: 'QC', postalCode: 'H1A 1A1' },
    status: 'SCHEDULED',
    scheduledDate: '2030-01-10',
    startsAt: '2030-01-11T01:00:00Z',
    endsAt: '2030-01-11T02:00:00Z',
    timeZone: 'America/Toronto',
  }
  const fetch = vi.fn<(url: string) => Promise<Response>>(async (url) => {
    if (url.endsWith('/api/projects?status=CREATED')) {
      return Response.json([{
        projectId: 18, clientName: 'Sophie Amelin', status: 'CREATED',
        quoteReference: '571', serviceAddress: scheduled.serviceAddress,
      }])
    }
    if (url.endsWith('/api/projects?status=SCHEDULED')) return Response.json([scheduled])
    return Response.json([])
  })
  vi.stubGlobal('fetch', fetch)
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
  const session: AccountSession = {
    account: ref({ role: 'OWNER', name: 'Leslie N.' }),
    getToken: async () => 'owner-token',
    signOut: async () => {},
  }
  const i18n = createI18n({ legacy: false, locale: 'en', messages: { en, fr } })
  await router.push('/owner')
  const page = mount(RouterView, {
    attachTo: document.body,
    global: {
      plugins: [router, i18n],
      provide: { [accountSessionKey as symbol]: session },
    },
  })

  try {
    await flushPromises()
    expect(page.get('header img').attributes('src')).toBe('/images/logo-mark.png')
    const card = page.get('section[aria-labelledby="owner-projects-heading"]')
    expect(card.get('h2').text()).toBe('Projects')
    const viewProjects = card.get('a[href="/owner/projects"]')
    expect(viewProjects.text()).toBe('View projects')
    await viewProjects.trigger('click')
    await flushPromises()
    await vi.waitFor(() => expect(page.get('h1').text()).toBe('Projects'))
    await vi.waitFor(() => expect(page.get('main h2').text()).toBe('Project 18 · Sophie Amelin'))
    expect(page.text()).toContain('Quote #571')
    expect(page.get('main a[href="/owner/projects/18"]').text()).toBe('Open project')
    expect(page.text()).not.toContain('Jordan Roy')
    await page.get('main a[href="/owner/projects?status=SCHEDULED"]').trigger('click')
    await vi.waitFor(() => expect(page.get('main h2').text()).toBe('Project 20 · Jordan Roy'))
    expect(page.findAll('main article')).toHaveLength(1)
    expect(page.text()).not.toContain('Sophie Amelin')
    expect(fetch.mock.lastCall?.[0]).toMatch(/projects\?status=SCHEDULED$/)
    expect(page.get('article[aria-labelledby="project-20"]').text()).toContain('Scheduled')
    expect(page.text()).toContain('Jordan Roy')
    expect(page.text()).toContain('22 Park, Montreal, QC H1A 1A1')
    expect(page.text()).toContain('Installation date: January 10, 2030')
    expect(page.text()).toContain('8:00 PM – 9:00 PM')
    fetch.mockResolvedValueOnce(Response.json({ ...scheduled, windowCount: 6, filmTypes: ['PRIVACY', 'SOLAR'] }))
    await page.get('a[href="/owner/projects/20"]').trigger('click')
    await vi.waitFor(() => expect(page.text()).toContain('Number of windows: 6'))
    expect(fetch.mock.lastCall?.[0]).toMatch(/projects\/20$/)
    expect(page.text()).toContain('Film types: Privacy, Solar')
    expect(page.text()).toContain('22 Park, Montreal, QC H1A 1A1')
    expect(page.get('time').text()).toContain('January 10, 2030')
    expect(page.text()).toContain('8:00 PM – 9:00 PM')
    expect(page.text()).not.toContain('View quote')
    i18n.global.locale.value = 'fr'
    await flushPromises()
    expect(page.text()).toContain('Types de films : Intimité, Protection solaire')
    expect(page.get('time').text()).toContain('10 janvier 2030')
    expect(page.text()).toContain('20:00 – 21:00')
    fetch.mockResolvedValueOnce(Response.json([]))
    await page.get('main a[href="/owner/projects?status=SCHEDULED"]').trigger('click')
    await vi.waitFor(() => expect(page.get('main [role="status"]').text()).toBe('Aucun projet planifié.'))
    expect(page.get('main nav [aria-current="page"]').text()).toBe('Planifiés')
    fetch.mockResolvedValueOnce(Response.json([]))
    await page.get('main nav a[href="/owner/projects"]').trigger('click')
    await vi.waitFor(() => expect(page.get('main [role="status"]').text()).toBe('Aucun projet à planifier.'))
    i18n.global.locale.value = 'en'
    await flushPromises()
    expect(page.get('main [role="status"]').text()).toBe('No projects to plan.')
  } finally {
    page.unmount()
  }
})
