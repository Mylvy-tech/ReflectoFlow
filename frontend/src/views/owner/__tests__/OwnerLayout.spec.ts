import { mount } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import OwnerLayout from '../OwnerLayout.vue'

async function mountLayout(signedIn: Account | null) {
  const account = shallowRef(signedIn)
  const empty = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: empty },
      { path: '/sign-in', name: 'sign-in', component: empty },
      { path: '/owner', name: 'owner-dashboard', component: empty },
    ],
  })
  await router.push('/owner')
  const wrapper = mount(OwnerLayout, {
    global: {
      plugins: [i18n, router],
      provide: {
        [accountSessionKey as symbol]: {
          account,
          getToken: async () => 'token',
          signOut: async () => {},
        },
      },
    },
  })
  await router.isReady()
  await new Promise((resolve) => setTimeout(resolve))
  return { wrapper, router, account }
}

describe('OwnerLayout', () => {
  it('sends a signed-out visitor to the sign-in page', async () => {
    const { wrapper, router } = await mountLayout(null)

    expect(wrapper.find('.owner-layout').exists()).toBe(false)
    expect(router.currentRoute.value.name).toBe('sign-in')
  })

  it('returns to the home page when the Owner signs out', async () => {
    const { wrapper, router, account } = await mountLayout({ role: 'OWNER', name: 'Leslie N.' })
    expect(wrapper.find('#owner-content').exists()).toBe(true)

    account.value = null
    await new Promise((resolve) => setTimeout(resolve))

    expect(router.currentRoute.value.name).toBe('home')
  })
})
