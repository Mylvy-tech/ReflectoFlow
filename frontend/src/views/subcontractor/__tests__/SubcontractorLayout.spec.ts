import { mount } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import SubcontractorLayout from '../SubcontractorLayout.vue'

async function mountLayout(account: Account | null) {
  const empty = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/quote-request', name: 'quote-request', component: empty },
      { path: '/subcontractor/work', name: 'subcontractor-work', component: empty },
    ],
  })
  await router.push('/subcontractor/work')
  const wrapper = mount(SubcontractorLayout, {
    global: {
      plugins: [i18n, router],
      provide: {
        [accountSessionKey as symbol]: {
          account: shallowRef(account),
          getToken: async () => 'token',
          signOut: async () => {},
        },
      },
    },
  })
  await router.isReady()
  await new Promise((resolve) => setTimeout(resolve))
  return { wrapper, router }
}

describe('SubcontractorLayout', () => {
  it('shows the Subcontractor workspace to a Subcontractor', async () => {
    const { wrapper } = await mountLayout({ role: 'SUBCONTRACTOR', name: 'Camille Martin' })

    expect(wrapper.find('.owner-layout').exists()).toBe(true)
    expect(wrapper.find('#subcontractor-content').exists()).toBe(true)
  })

  it('sends any other account away', async () => {
    const { wrapper, router } = await mountLayout({ role: 'OWNER', name: 'Leslie N.' })

    expect(wrapper.find('.owner-layout').exists()).toBe(false)
    expect(router.currentRoute.value.name).toBe('quote-request')
  })
})
