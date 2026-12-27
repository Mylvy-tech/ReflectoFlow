// US-63: the site header is on every public page, so a Visitor can always go back home
import { flushPromises, mount } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import App from '@/App.vue'
import { clerkTexts } from '@/auth/clerkTexts'
import { i18n } from '@/i18n'
import router from '@/router'

const { updateClerkOptions } = vi.hoisted(() => ({
  updateClerkOptions: vi.fn<(options: { localization: unknown }) => void>(),
}))

// A Visitor: Clerk is loaded but nobody is signed in
vi.mock('@clerk/vue', () => ({
  useAuth: () => ({
    isLoaded: shallowRef(true),
    isSignedIn: shallowRef(false),
    userId: shallowRef(null),
    getToken: shallowRef(async () => null),
    signOut: shallowRef(async () => undefined),
  }),
  useUser: () => ({ user: shallowRef(null) }),
  updateClerkOptions,
  SignIn: { template: '<div />' },
  UserButton: { template: '<div data-test="user-button" />' },
}))

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn(async () => Response.json({})))
})

afterEach(() => {
  vi.unstubAllGlobals()
  i18n.global.locale.value = 'fr'
})

async function mountAppAt(path: string) {
  await router.push(path)
  await router.isReady()
  const app = mount(App, { global: { plugins: [router, i18n] } })
  await flushPromises()
  return app
}

it('takes a Visitor from the quote form back to the home page with the logo', async () => {
  const app = await mountAppAt('/quote-request')
  try {
    const logo = app.get('header a.brand')
    expect(logo.attributes('href')).toBe('/')

    await logo.trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('home'), { timeout: 10_000 })
  } finally {
    app.unmount()
  }
})

it('shows the site footer on the quote form too', async () => {
  const app = await mountAppAt('/quote-request')
  try {
    expect(app.find('footer a[href="tel:+15146210031"]').exists()).toBe(true)
  } finally {
    app.unmount()
  }
})

it('shows "Mon espace" to a Visitor who is not signed in', async () => {
  const app = await mountAppAt('/quote-request')
  try {
    expect(app.get('[data-test="site-account"]').attributes('href')).toBe('/sign-in')
    expect(app.find('[data-test="user-button"]').exists()).toBe(false)
  } finally {
    app.unmount()
  }
})

// RFS-89 must keep working: the header language button also switches the Clerk sign-in box
it('switches the page and the Clerk sign-in box to English', async () => {
  const app = await mountAppAt('/sign-in')
  try {
    await app.get('[data-test="language-en"]').trigger('click')
    await flushPromises()

    expect(document.documentElement.lang).toBe('en')
    expect(updateClerkOptions).toHaveBeenCalledWith({ localization: clerkTexts('en') })
    // The button now offers French
    expect(app.find('[data-test="language-fr"]').exists()).toBe(true)
  } finally {
    app.unmount()
  }
})

// Review of PR #24: the section links (/#services…) point to the home page too,
// but only "Accueil" may be announced as the current page
it('marks only the home link as the current page on the home page', async () => {
  const app = await mountAppAt('/')
  try {
    const current = app.findAll('header nav a[aria-current="page"]')
    expect(current.map((link) => link.text())).toEqual(['Accueil'])
  } finally {
    app.unmount()
  }
})

// Review of PR #24: the public footer no longer says "course prototype"
it('does not show the course prototype notice in the footer', async () => {
  const app = await mountAppAt('/')
  try {
    expect(app.get('footer').text()).not.toContain('Prototype')
  } finally {
    app.unmount()
  }
})

// Review of PR #24: the section links still work: on a phone, "FAQ" in the open menu
// goes to the FAQ section of the home page and closes the menu
it('goes to a home page section from the menu and closes the menu', async () => {
  const app = await mountAppAt('/quote-request')
  try {
    await app.get('.menu-button').trigger('click')
    expect(app.find('.header-panel.is-open').exists()).toBe(true)

    const faq = app.findAll('header nav a').find((link) => link.text() === 'FAQ')
    expect(faq?.attributes('href')).toBe('/#faq')
    await faq!.trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/#faq'), { timeout: 10_000 })
    expect(app.find('.header-panel.is-open').exists()).toBe(false)
  } finally {
    app.unmount()
  }
})