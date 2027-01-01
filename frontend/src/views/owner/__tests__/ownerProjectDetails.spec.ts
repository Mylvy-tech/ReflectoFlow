import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import { RouterView } from 'vue-router'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import router from '@/router'

afterEach(() => {
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

async function openAsOwner(path: string) {
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
  const session: AccountSession = {
    account: ref({ role: 'OWNER', name: 'Leslie N.' }),
    getToken: async () => 'owner-token',
    signOut: async () => {},
  }
  await router.push(path)
  return mount(RouterView, {
    attachTo: document.body,
    global: {
      plugins: [router, createI18n({ legacy: false, locale: 'en', messages: { en } })],
      provide: { [accountSessionKey as symbol]: session },
    },
  })
}

it('lets the Owner return to Projects when the requested installation is unavailable', async () => {
  vi.stubGlobal('fetch', vi.fn<typeof globalThis.fetch>().mockResolvedValue(new Response(null, { status: 404 })))
  const page = await openAsOwner('/owner/projects/42')

  try {
    await flushPromises()
    expect(page.get('[role="alert"]').text()).toBe('Project not found.')
    expect(page.get('main a[href="/owner/projects"]').text()).toBe('Back to projects')
  } finally {
    page.unmount()
  }
})

it('ignores a stale scheduled query when opening a created project', async () => {
  const fetch = vi.fn<typeof globalThis.fetch>().mockResolvedValue(Response.json({
    projectId: 42, quoteReference: '1042', status: 'CREATED', clientName: 'Sophie Amelin',
    serviceAddress: { street: '123 Main', city: 'Montreal' },
  }))
  vi.stubGlobal('fetch', fetch)
  const page = await openAsOwner('/owner/projects/42?status=SCHEDULED')
  try {
    await flushPromises()
    expect(fetch.mock.lastCall?.[0]).toMatch(/projects\/42$/)
    expect(page.get('main a[href="/owner/projects/42/quote"]').text()).toBe('View quote')
  } finally {
    page.unmount()
  }
})

it('shows the saved quote breakdown and returns to its Project', async () => {
  const project = {
    projectId: 42,
    quoteReference: '1042',
    clientName: 'Sophie Amelin',
    serviceAddress: { street: '123 Main', city: 'Montreal' },
    status: 'CREATED',
  }
  const quote = {
    details: {
      quoteId: 1042, status: 'ACCEPTED', materialAmount: 200, labourAmount: 150,
      labourHours: 2, hourlyRate: 75, subtotal: 350, gstRate: 0.05, gstAmount: 17.50,
      qstRate: 0.09975, qstAmount: 34.91, totalAmount: 402.41,
    },
    lines: [{ filmType: 'SOLAR', areaSqm: 2, pricePerSqm: 100, lineTotal: 200 }],
  }
  vi.stubGlobal('fetch', vi.fn((url: string) => {
    if (url.endsWith('/api/projects/42/quote')) return Promise.resolve(Response.json(quote))
    if (url.endsWith('/api/projects/42')) return Promise.resolve(Response.json(project))
    return Promise.resolve(new Response(null, { status: 404 }))
  }))
  const page = await openAsOwner('/owner/projects/42/quote')

  try {
    await vi.waitFor(() => expect(page.get('main h1').text()).toBe('Approved quote: #1042'))
    expect(page.get('main dl').text()).toContain('2 m² × $100.00/m²')
    expect(page.get('main dl').text()).toContain('$402.41')
    const back = page.get('main a[href="/owner/projects/42"]')
    expect(back.text()).toBe('Back to project')
    await back.trigger('click')
    await vi.waitFor(() => expect(page.get('main h1').text()).toBe('Project 42 · Sophie Amelin'))
  } finally {
    page.unmount()
  }
})
