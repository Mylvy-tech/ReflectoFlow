import { flushPromises, mount } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, expect, it, vi } from 'vitest'
import App from '@/App.vue'
import { i18n } from '@/i18n'
import router from '@/router'

type FetchApi = (url: string, request?: RequestInit) => Promise<Response>

const signOut = vi.hoisted(() => vi.fn<() => Promise<void>>())
let clerkUserId = 'user_owner'

vi.mock('@clerk/vue', () => ({
  useAuth: () => ({
    isLoaded: shallowRef(true),
    isSignedIn: shallowRef(true),
    userId: shallowRef(clerkUserId),
    getToken: shallowRef(async () => clerkUserId + '-session-token'),
    signOut: shallowRef(signOut),
  }),
  useUser: () => ({ user: shallowRef({ fullName: 'Camille Roy' }) }),
  SignIn: { template: '<div />' },
}))

afterEach(() => vi.unstubAllGlobals())

it('opens the incoming quote requests page from the Owner dashboard when the route is present', async () => {
  const reviewRouter = createRouter({ history: createMemoryHistory(), routes: router.options.routes })
  reviewRouter.addRoute({
    name: 'owner-new-quote-requests',
    path: '/owner/quote-requests',
    component: { template: '<h1>Nouvelles demandes</h1>' },
    meta: { allowedRoles: ['OWNER'] },
  })
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role: 'OWNER' })
    }
    expect(url).toContain('/invitations/to-retry')
    return Response.json([])
  }))
  await reviewRouter.push('/owner')
  const app = mount(App, { global: { plugins: [reviewRouter, i18n] } })
  try {
    await flushPromises()
    const reviewLink = app.get('a[href="/owner/quote-requests"]')
    expect(reviewLink.text()).toBe('Examiner les demandes')
    await reviewLink.trigger('click')
    await vi.waitFor(() => expect(app.get('h1').text()).toBe('Nouvelles demandes'), { timeout: 5000 })
  } finally {
    app.unmount()
  }
})

it('opens the Owner form and sends an invitation with the Clerk session token', async () => {
  const fetchApi = vi.fn<FetchApi>(async (url, request) => {
    const token = new Headers(request?.headers).get('Authorization')
    expect(token).toBe('Bearer user_owner-session-token')
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role: 'OWNER' })
    }

    expect(url).toMatch(/\/api\/subcontractors$/)
    expect(request?.method).toBe('POST')
    return Response.json({
      id: 12,
      fullName: 'Jean Roy',
      email: 'jean@example.com',
      phone: '5145551234',
      status: 'ACTIVE',
      accountLinked: false,
      invitationStatus: 'SENT',
    }, { status: 201 })
  })
  vi.stubGlobal('fetch', fetchApi)
  await router.push('/owner/subcontractors/new')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await flushPromises()
    expect(app.get('h1').text()).toBe('Ajouter un sous-traitant')
    expect(app.get('header').find('img').exists()).toBe(false)
    expect(app.get('footer').text()).not.toContain('Résidentiel et commercial')
    expect(app.get('footer').text()).not.toContain('Nous joindre')
    expect(app.get('footer').find('a[href^="tel:"]').exists()).toBe(false)
    expect(app.get('footer').find('a[href^="mailto:"]').exists()).toBe(false)
    await app.get('#fullName').setValue('Jean Roy')
    await app.get('#email').setValue('jean@example.com')
    await app.get('#phone').setValue('5145551234')
    await app.get('form').trigger('submit')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/owner/subcontractors/12'), { timeout: 5000 })
    expect(fetchApi).toHaveBeenCalledTimes(2)
  } finally {
    app.unmount()
  }
})

it('links the invited Subcontractor after loading the signed-in account', async () => {
  clerkUserId = 'user_subcontractor'
  const fetchApi = vi.fn<FetchApi>(async (url, request) => {
    const token = new Headers(request?.headers).get('Authorization')
    expect(token).toBe('Bearer user_subcontractor-session-token')
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: clerkUserId, role: 'SUBCONTRACTOR' })
    }
    expect(request?.method).toBe('POST')
    return Response.json({ id: 12, accountLinked: true })
  })
  vi.stubGlobal('fetch', fetchApi)
  await router.push('/owner')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    // Same 5 s limit as the other App tests: under coverage the redirect can pass 1 s
    await vi.waitFor(() => {
      expect(fetchApi).toHaveBeenCalledWith(
        expect.stringContaining('/api/subcontractors/me/account-link'),
        expect.objectContaining({ method: 'POST' }),
      )
    }, { timeout: 5000 })
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('forbidden'), { timeout: 5000 })
  } finally {
    app.unmount()
    clerkUserId = 'user_owner'
  }
})

// US-63: the home page is public, but a signed-in Owner who opens it goes to the dashboard
it('sends a signed-in Owner who opens the home page to the dashboard', async () => {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role: 'OWNER' })
    }
    return Response.json([])
  }))
  await router.push('/')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('owner-dashboard'), { timeout: 5000 })
  } finally {
    app.unmount()
  }
})

// US-11: after the sign-up a Client arrives on My requests, and the header leads back there.
// Fails if /start ignores the page to open, or if the link is missing.
it('opens My requests after a Client creates an account', async () => {
  clerkUserId = 'user_client'
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.endsWith('/api/auth/me')) return Response.json({ userId: 'user_client', role: 'CLIENT' })
    expect(url).toMatch(/\/api\/client\/requests$/)
    return Response.json([])
  }))
  await router.push('/start?redirect=/client/requests')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await vi.waitFor(() => expect(app.find('[data-test="my-requests-empty"]').exists()).toBe(true), { timeout: 5000 })
    expect(app.get('[data-test="my-requests-link"]').attributes('href')).toBe('/client/requests')
  } finally {
    app.unmount()
    clerkUserId = 'user_owner'
  }
})

it('lets a client sign out directly from the header and retry a failed sign-out', async () => {
  vi.stubGlobal('fetch', vi.fn<FetchApi>(async () => Response.json({ userId: 'user_owner', role: 'CLIENT' })))
  signOut.mockRejectedValueOnce(new Error('Offline')).mockResolvedValueOnce(undefined)
  await router.push('/sign-in')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await flushPromises()
    const button = app.get('header [data-test="site-sign-out"]')
    expect(button.text()).toBe('Déconnexion')
    expect(app.find('[data-test="site-account"]').exists()).toBe(false)
    await button.trigger('click')
    await flushPromises()
    expect(app.get('header [role="alert"]').text()).toBe('La déconnexion a échoué. Réessayez.')
    expect(button.attributes('disabled')).toBeUndefined()
    await button.trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('home'))
    expect(signOut).toHaveBeenCalledTimes(2)
  } finally {
    app.unmount()
  }
})

// US-63 + RFS-46: a Subcontractor who opens the home page goes to "My work"
it('sends a signed-in Subcontractor who opens the home page to their work', async () => {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role: 'SUBCONTRACTOR' })
    }
    return Response.json([])
  }))
  await router.push('/')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('subcontractor-work'), { timeout: 5000 })
  } finally {
    app.unmount()
  }
})

// US-18: a Client who signed in to approve a quote goes back to that quote, not to the quote form.
// Fails if /start ignores the return path, or follows it for another role.
it.each([
  ['CLIENT', '/client/quotes/56'],
  ['OWNER', '/owner'],
])('after sign-in, /start?redirect=/client/quotes/56 sends a %s to %s', async (role, path) => {
  vi.stubGlobal('fetch', vi.fn<FetchApi>(async (url) => {
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role })
    }
    // The quote page itself is not under test here
    if (url.includes('/api/client/quotes/')) return new Response(null, { status: 404 })
    return Response.json([])
  }))
  await router.push('/start?redirect=%2Fclient%2Fquotes%2F56')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe(path), { timeout: 5000 })
  } finally {
    app.unmount()
  }
})

// US-63: after sign-in Clerk opens /start, which sends each role to its first page
it.each([
  ['CLIENT', 'client-dashboard'],
  ['OWNER', 'owner-dashboard'],
  ['SUBCONTRACTOR', 'subcontractor-work'],
])('sends a signed-in %s from /start to %s', async (role, page) => {
  vi.stubGlobal('fetch', vi.fn<FetchApi>(async (url) => {
    if (url.endsWith('/api/auth/me')) {
      return Response.json({ userId: 'user_owner', role })
    }
    if (url.endsWith('/api/client/appointments')) {
      return Response.json({ timeZone: 'America/Toronto', upcoming: [], toSchedule: [], past: [] })
    }
    return Response.json([])
  }))
  await router.push('/start')
  const app = mount(App, { global: { plugins: [router, i18n] } })
  try {
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe(page), { timeout: 5000 })
    expect(app.find('header a[href="/client"]').exists()).toBe(role === 'CLIENT')
  } finally {
    app.unmount()
  }
})
