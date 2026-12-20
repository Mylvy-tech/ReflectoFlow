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

it('lets the Owner return to Projects when the requested installation is unavailable', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 404 })))
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
  const session: AccountSession = {
    account: ref({ role: 'OWNER', name: 'Leslie N.' }),
    getToken: async () => 'owner-token',
    signOut: async () => {},
  }
  await router.push('/owner/projects/9f714dc7-21f2-4838-b924-618aba412421')
  const page = mount(RouterView, {
    attachTo: document.body,
    global: {
      plugins: [router, createI18n({ legacy: false, locale: 'en', messages: { en } })],
      provide: { [accountSessionKey as symbol]: session },
    },
  })

  try {
    await flushPromises()
    expect(page.get('[role="alert"]').text()).toBe('Project not found.')
    expect(page.get('main a[href="/owner/projects"]').text()).toBe('Back to projects')
  } finally {
    page.unmount()
  }
})
