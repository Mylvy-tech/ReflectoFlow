import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import App from '@/App.vue'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import appRouter from '@/router'
import type { AssignedWork } from '@/types/subcontractorWork'

vi.mock('@/views/QuoteRequestView.vue', () => ({ default: { template: '<h1>Request a quote</h1>' } }))

let previousLocale: typeof i18n.global.locale.value

beforeEach(() => {
  previousLocale = i18n.global.locale.value
  i18n.global.locale.value = 'en'
})

afterEach(() => {
  i18n.global.locale.value = previousLocale
  vi.unstubAllGlobals()
})

it('records, corrects, and carries the assigned surfaces before a confirmed exit clears the draft', async () => {
  const fixture = {
    type: 'SITE_EVALUATION',
    id: 42,
    quoteRequestId: '328c5cd5-7432-4e39-8bb0-62d03a9278cc',
    clientName: 'Marie Tremblay',
    clientPhone: '5145550130',
    street: '84 rue des Érables',
    city: 'Longueuil',
    province: 'QC',
    postalCode: 'J4H 2C3',
    startsAt: '2027-03-15T14:00:00Z',
    endsAt: '2099-01-15T16:00:00Z',
    status: 'IN_PROGRESS',
  } satisfies AssignedWork
  let fieldErrors: Record<string, string> = { expectedWorkHours: 'Enter the expected work time in hours.' }
  const invalidSubmission = () => Response.json({
    errors: Object.entries(fieldErrors).map(([field, message]) => ({ field, message })),
  }, { status: 400 })
  const readEvaluation = vi.fn<(url: string, options?: RequestInit) => Promise<Response>>(async (url, options) => {
    if (options?.method === 'PATCH') return invalidSubmission()
    if (url.includes('/api/subcontractors/me/')) return Response.json([])
    return Response.json(fixture)
  })
  vi.stubGlobal('fetch', readEvaluation)

  const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille' }
  const account = shallowRef<Account | null>(subcontractor)
  const router = createRouter({ ...appRouter.options, history: createMemoryHistory(), scrollBehavior: undefined })
  const surfacesUrl = '/subcontractor/work/42/surfaces'
  const detailsUrl = '/subcontractor/work/42'
  await router.push(detailsUrl)
  await router.isReady()
  const wrapper = mount(App, {
    attachTo: document.body,
    global: {
      plugins: [createPinia(), router, i18n],
      provide: { [accountSessionKey as symbol]: { account, getToken: async () => 'sub-token' } },
    },
  })

  async function click(label: string) {
    const button = await vi.waitFor(() => {
      const match = wrapper.findAll('button, a').find((candidate) => candidate.text().trim() === label && candidate.isVisible())
      if (!match) throw new Error(`Button not visible: ${label}`)
      return match
    }, { timeout: 10_000 })
    await button.trigger('click')
    await flushPromises()
  }

  const set = (field: string, value: string) => wrapper.get(`#surface-${field}`).setValue(value)
  const submit = () => wrapper.get('form[aria-labelledby="surface-form-title"]').trigger('submit')
  const row = () => wrapper.get('ol.recorded-surfaces li').text()

  try {
    await vi.waitFor(() => expect(wrapper.get('[data-test="detail-card"]').get('h2').text()).toBe(`Site evaluation · #${fixture.quoteRequestId}`))
    await click('Record site evaluation')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe(surfacesUrl), { timeout: 10_000 })
    await click('Add a surface')
    expect(readEvaluation).toHaveBeenCalledWith(
      expect.stringMatching(/\/api\/site-evaluations\/42$/),
      expect.objectContaining({ method: 'GET', headers: expect.objectContaining({ Authorization: 'Bearer sub-token' }) }),
    )
    expect(wrapper.get('aside').text()).toContain(`Request #${fixture.quoteRequestId}`)
    await submit()
    expect(wrapper.get('[role="alert"]').text()).toContain('Required information is missing')

    await set('location', 'Office window')
    await set('width', '120,5')
    await set('height', '80')
    await set('quantity', '2')
    await set('recommendedFilm', 'UV')
    await set('materialAmount', '2.4')
    await set('width', '120,501')
    await submit()
    expect(wrapper.get('#surface-width-error').text()).toContain('no more than two decimal places')
    await set('width', '120,500')
    await submit()
    expect(row()).toContain('120.5 cm × 80 cm · 2')

    await click('Edit surface 1')
    await set('width', '0')
    await submit()
    expect(wrapper.get('#surface-width').attributes('aria-invalid')).toBe('true')
    await set('width', '125')
    await submit()
    expect(row()).toContain('125 cm × 80 cm · 2')

    await click('Add another surface')
    await set('location', 'Garage window')
    await set('width', '100')
    await set('height', '80')
    await set('quantity', '1')
    await set('recommendedFilm', 'PRIVACY')
    await submit()

    await click('Continue')
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('subcontractor-installation-details')
      expect(wrapper.text()).toContain('Step 2 of 3 · Installation details')
    }, { timeout: 10_000 })
    await click('Review evaluation')
    expect(wrapper.get('#evaluation-hours-error').text()).toBe('Enter the expected work time in hours.')

    await wrapper.get('#evaluation-hours').setValue('.5')
    await click('Review evaluation')
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('Review evaluation'))
    expect(wrapper.text()).toContain('0.5 h')
    await click('Edit installation details')
    await vi.waitFor(() => expect(wrapper.text()).toContain('Step 2 of 3 · Installation details'))

    await wrapper.get('#evaluation-hours').setValue(',5')
    await click('Review evaluation')
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('Review evaluation'))
    expect(wrapper.text()).toContain('0.5 h')
    await click('Edit installation details')
    await vi.waitFor(() => expect(wrapper.text()).toContain('Step 2 of 3 · Installation details'))

    await wrapper.get('#evaluation-hours').setValue('2,501')
    await click('Review evaluation')
    expect(wrapper.get('#evaluation-hours-error').text()).toContain('no more than two decimal places')
    await wrapper.get('#evaluation-hours').setValue('2,5')
    await wrapper.get('#evaluation-notes').setValue('Use the side door.')
    await wrapper.get('a[href$="/surfaces"]').trigger('click')
    await click('Continue')
    expect((wrapper.get('#evaluation-notes').element as HTMLTextAreaElement).value).toBe('Use the side door.')
    await click('Review evaluation')
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('Review evaluation'))
    await vi.waitFor(() => expect(row()).toContain('UV'))
    readEvaluation.mockRejectedValueOnce(new TypeError('Offline'))
    await click('Submit evaluation')
    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').classes()).toContain('notice-warning'))
    expect(row()).toContain('UV')
    await click('Review entries')
    let finishSave!: (response: Response) => void
    const pendingSave = new Promise<Response>((resolve) => { finishSave = resolve })
    readEvaluation.mockReturnValueOnce(pendingSave)
    await click('Submit evaluation')
    expect(wrapper.get('h1').text()).toBe('Saving the evaluation')
    await router.push('/subcontractor/work/42/installation-details')
    expect(router.currentRoute.value.name).toBe('subcontractor-evaluation-review')
    finishSave(invalidSubmission())
    await vi.waitFor(() => expect(wrapper.get('#evaluation-hours-error').text()).toBe('Enter the expected work time in hours.'))
    expect((wrapper.get('#evaluation-notes').element as HTMLTextAreaElement).value).toBe('Use the side door.')
    expect(document.activeElement?.id).toBe('evaluation-hours')

    fieldErrors = {
      'windowMeasurements[0].width': 'Enter a width greater than 0.',
      'windowMeasurements[1].height': 'Enter a height greater than 0.',
      expectedWorkHours: 'Enter the expected work time in hours.',
    }
    await wrapper.get('#evaluation-hours').setValue('3')
    await click('Review evaluation')
    await click('Submit evaluation')
    await vi.waitFor(() => expect(wrapper.get('#surface-width').attributes('aria-invalid')).toBe('true'))
    expect(wrapper.get('#surface-width-error').text()).toBe('Enter a width greater than 0.')
    expect(document.activeElement?.id).toBe('surface-width')
    expect((wrapper.get('#surface-location').element as HTMLInputElement).value).toBe('Office window')
    await set('width', '126')
    await submit()
    await click('Continue')
    await vi.waitFor(() => expect(document.activeElement?.id).toBe('surface-height'))
    expect(wrapper.get('#surface-height-error').text()).toBe('Enter a height greater than 0.')
    expect((wrapper.get('#surface-location').element as HTMLInputElement).value).toBe('Garage window')
    await set('height', '81')
    await submit()
    await click('Continue')
    await vi.waitFor(() => expect(wrapper.get('#evaluation-hours-error').text()).toBe('Enter the expected work time in hours.'))
    await wrapper.get('a[href$="/surfaces"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('Recorded surfaces'))
    await click('Exit')
    await click('Keep working')
    expect(row()).toContain('Office window')

    const secondReference = '8645cbf2-1cb6-4e15-af4c-8b53aeb69e0d'
    readEvaluation.mockResolvedValueOnce(Response.json({ ...fixture, id: 43, quoteRequestId: secondReference }))
    const secondEvaluation = router.push('/subcontractor/work/43/surfaces')
    await click('Exit without submitting')
    await secondEvaluation
    await vi.waitFor(() => expect(wrapper.get('aside').text()).toContain(`Request #${secondReference}`))
    expect(wrapper.text()).toContain('No surfaces added.')
    expect(wrapper.text()).not.toContain('Office window')

    readEvaluation.mockResolvedValueOnce(new Response(null, { status: 404 }))
    await router.push('/subcontractor/work/44/surfaces')
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('Evaluation unavailable'))
    expect(wrapper.find('aside').exists()).toBe(false)
    i18n.global.locale.value = 'fr'
    await flushPromises()
    expect(wrapper.get('#subcontractor-content a[href="/subcontractor/work"]').text()).toBe('Retour au travail assigné')

    i18n.global.locale.value = 'en'
    await router.push(surfacesUrl)
    await click('Add a surface')
    await set('location', 'Private window')
    await set('width', '90')
    await set('height', '80')
    await set('quantity', '1')
    await set('recommendedFilm', 'HEAT')
    await submit()
    expect(row()).toContain('Private window')

    account.value = null
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('home'), { timeout: 5000 })
    account.value = { ...subcontractor }
    await router.push(detailsUrl)
    await click('Record site evaluation')
    await vi.waitFor(() => expect(wrapper.text()).toContain('No surfaces added.'))
    expect(wrapper.text()).not.toContain('Private window')

    i18n.global.locale.value = 'fr'
    readEvaluation.mockResolvedValueOnce(new Response(null, { status: 404 }))
    await router.push(detailsUrl)
    await vi.waitFor(() => expect(wrapper.get('[data-test="detail-load-error"]').text()).toContain('ne vous est plus assignée'))
  } finally {
    wrapper.unmount()
  }
}, 30_000)