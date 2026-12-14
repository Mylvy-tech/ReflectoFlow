// US-63 (RFS-87): the public home page
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, describe, expect, it } from 'vitest'
import HomeView from '@/views/HomeView.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import { i18n } from '@/i18n'

// A small router with the two pages the home page links to
function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: HomeView },
      { path: '/quote-request', name: 'quote-request', component: { template: '<h1>Form</h1>' } },
      { path: '/sign-in', component: { template: '<div />' } },
    ],
  })
}

async function mountPage(component = HomeView) {
  const router = makeRouter()
  await router.push('/')
  const wrapper = mount(component, { global: { plugins: [router, i18n] } })
  return { wrapper, router }
}

afterEach(() => {
  i18n.global.locale.value = 'fr'
})

describe('HomeView', () => {
  // AC 1: the services (film types), each with a picture and a short description
  it('shows the six films, each with its picture and description', async () => {
    const { wrapper } = await mountPage()

    const services = wrapper.findAll('[data-test="home-service"]')
    expect(services).toHaveLength(6)

    const mirror = services[0]!
    expect(mirror.get('h3').text()).toBe('Pellicule miroir')
    expect(mirror.text()).toContain('Effet miroir de jour')
    // The picture is there and described for screen readers
    expect(mirror.get('img').attributes('src')).toBe('/images/home/mirror-film.webp')
    expect(mirror.get('img').attributes('alt')).toBe('Pellicule miroir')

    // Every card has a picture with a description (no empty alt)
    for (const service of services) {
      expect(service.get('img').attributes('alt')).not.toBe('')
    }
  })

  // AC 2: "Request a quote" opens the quote request form
  it('opens the quote request form from the hero button', async () => {
    const { wrapper, router } = await mountPage()

    const button = wrapper.get('[data-test="home-request-quote"]')
    expect(button.text()).toBe('Demander une soumission gratuite')

    await button.trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/quote-request')
  })

  // AC 3: the phone number and the email of the company are on the page
  it('shows the company phone number and email', async () => {
    const { wrapper } = await mountPage()

    // The "@" must survive the translation file (vue-i18n treats a bare "@" as a link)
    expect(wrapper.get('.faq-intro').text()).toContain('514-621-0031')
    expect(wrapper.get('.faq-intro').text()).toContain('RS.partners@hotmail.com')
  })

  it('has phone and email links in the site footer', async () => {
    const { wrapper } = await mountPage(SiteFooter)

    expect(wrapper.get('a[href="tel:+15146210031"]').text()).toBe('514-621-0031')
    expect(wrapper.get('a[href="mailto:RS.partners@hotmail.com"]').text()).toBe('RS.partners@hotmail.com')
    // Figma: "Mon espace" goes to the sign-in page
    expect(wrapper.get('a[href="/sign-in"]').text()).toBe('Mon espace')
  })

  // DoD: French and English
  it('shows the page in English when the language is English', async () => {
    i18n.global.locale.value = 'en'
    const { wrapper } = await mountPage()

    expect(wrapper.get('h1').text()).toContain('More comfort.')
    expect(wrapper.get('[data-test="home-request-quote"]').text()).toBe('Request a free quote')
    expect(wrapper.findAll('[data-test="home-service"]')[0]!.get('h3').text()).toBe('Mirror film')
  })
})
