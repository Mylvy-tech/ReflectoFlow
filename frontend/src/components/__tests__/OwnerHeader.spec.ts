import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount, RouterLinkStub } from '@vue/test-utils'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'

import OwnerHeader from '../OwnerHeader.vue'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import type { AccountSession } from '@/auth/accountSession'

// signOut is a mock: each test chooses whether it works
function mountHeader(signOut: AccountSession['signOut'] = vi.fn<AccountSession['signOut']>()) {
  const session: AccountSession = {
    account: ref({ role: 'OWNER', name: 'rida  ben ali' }),
    getToken: async () => 'owner-token',
    signOut,
  }
  const i18n = createI18n({ legacy: false, locale: 'en', messages: { fr, en } })
  const wrapper = mount(OwnerHeader, {
    props: { session },
    global: { plugins: [i18n], stubs: { RouterLink: RouterLinkStub } },
  })
  return { wrapper, i18n }
}

function signOutButton(wrapper: ReturnType<typeof mountHeader>['wrapper']) {
  return wrapper.findAll('button').find((button) => button.text() === en.owner.signOut)!
}

describe('OwnerHeader', () => {
  // Fails if the Owner's name or initials are wrong (the initials take the first two words)
  it("shows the Owner's name and initials", () => {
    const { wrapper } = mountHeader()

    expect(wrapper.get('.owner-account').text()).toBe('RB rida  ben ali')
  })

  // Fails if the button does not switch the language, or shows the wrong language to switch to
  it('switches between French and English', async () => {
    const { wrapper, i18n } = mountHeader()
    const button = wrapper.get('.owner-language')
    expect(button.text()).toBe('FR')

    await button.trigger('click')
    expect(i18n.global.locale.value).toBe('fr')
    expect(button.text()).toBe('EN')

    await button.trigger('click')
    expect(i18n.global.locale.value).toBe('en')
  })

  // Fails if "Sign out" does not call the session, or shows an error when it worked
  it('signs the Owner out', async () => {
    const signOut = vi.fn<AccountSession['signOut']>().mockResolvedValue()
    const { wrapper } = mountHeader(signOut)

    await signOutButton(wrapper).trigger('click')
    await flushPromises()

    expect(signOut).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  // Fails if a failed sign-out is silent
  it('shows a message when signing out fails', async () => {
    const { wrapper } = mountHeader(vi.fn<AccountSession['signOut']>().mockRejectedValue(new Error('offline')))

    await signOutButton(wrapper).trigger('click')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toBe(en.owner.signOutError)
  })

  // Fails if a second click while signing out calls sign-out again
  it('signs out only once when the button is clicked twice', async () => {
    const signOut = vi.fn<AccountSession['signOut']>().mockReturnValue(new Promise(() => {}))
    const { wrapper } = mountHeader(signOut)

    await signOutButton(wrapper).trigger('click')
    await signOutButton(wrapper).trigger('click')

    expect(signOut).toHaveBeenCalledTimes(1)
    expect(signOutButton(wrapper).attributes('aria-busy')).toBe('true')
  })
})

describe('OwnerHeader in the Subcontractor portal', () => {
  it('links to My work and to the availability', () => {
    const session: AccountSession = {
      account: ref({ role: 'SUBCONTRACTOR', name: 'Camille Martin' }),
      getToken: async () => 'sub-token',
      signOut: vi.fn<AccountSession['signOut']>(),
    }
    const i18n = createI18n({ legacy: false, locale: 'en', messages: { fr, en } })
    const wrapper = mount(OwnerHeader, {
      props: { session, portal: 'subcontractor' },
      global: { plugins: [i18n], stubs: { RouterLink: RouterLinkStub } },
    })

    const links = wrapper.findAllComponents(RouterLinkStub)
    expect(links.map((link) => link.props('to'))).toEqual([
      { name: 'subcontractor-work' },
      { name: 'subcontractor-work' },
      { name: 'subcontractor-availability' },
    ])
    expect(wrapper.text()).toContain('My work')
    expect(wrapper.text()).toContain(en.availability.navigation)
    expect(wrapper.findAll('button').find((button) => button.text() === 'Today')?.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).not.toContain(en.owner.pricing)
  })
})
