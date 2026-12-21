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

it('opens Projects from the Owner dashboard and switches between scheduled and awaiting scheduling', async () => {
  const fetch = vi.fn<(url: string) => Promise<Response>>((url) => Promise.resolve(Response.json(
    url.endsWith('/api/projects?status=CREATED')
      ? [{
          projectId: 18,
          quoteReference: '1042',
          clientName: 'Sophie Amelin',
          serviceAddress: { street: '123 Main', city: 'Montreal' },
          status: 'CREATED',
        }, {
          projectId: 19,
          quoteReference: '1043',
          clientName: 'Camille Roy',
          serviceAddress: { street: '456 Main', city: 'Montreal' },
          status: 'CREATED',
        }]
      : [],
  )))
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
    expect(page.text()).toContain('123 Main, Montreal')
    expect(page.text()).toContain('Quote #1042')
    expect(page.get('article[aria-labelledby="project-18"]').get('a[href="/owner/projects/18"]').text()).toBe('Open project')
    expect(page.get('article[aria-labelledby="project-19"]').get('a[href="/owner/projects/19"]').text()).toBe('Open project')
    expect(page.get('a[aria-current="page"]').text()).toBe('Awaiting scheduling')

    await page.get('a[href="/owner/projects?status=SCHEDULED"]').trigger('click')
    await flushPromises()
    expect(page.text()).not.toContain('Sophie Amelin')
    expect(page.get('a[aria-current="page"]').text()).toBe('Scheduled')

    i18n.global.locale.value = 'fr'
    fetch.mockResolvedValueOnce(Response.json([]))
    await page.get('a[href="/owner/projects"]').trigger('click')
    await flushPromises()
    expect(page.get('h1').text()).toBe('Projets')
    expect(page.get('a[aria-current="page"]').text()).toBe('À planifier')
    expect(page.get('main [role="status"]').text()).toBe(
      'Les soumissions approuvées à planifier apparaîtront ici.',
    )

    i18n.global.locale.value = 'en'
    await flushPromises()
    expect(page.get('main [role="status"]').text()).toBe('Approved quotes will appear here while they await scheduling.')
  } finally {
    page.unmount()
  }
})
