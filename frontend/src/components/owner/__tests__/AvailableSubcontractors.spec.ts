import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import en from '@/i18n/en.json'
import fr from '@/i18n/fr.json'
import AvailableSubcontractors from '../AvailableSubcontractors.vue'

const session: AccountSession = {
  account: ref({ role: 'OWNER', name: 'Leslie N.' }),
  getToken: async () => 'owner-token',
  signOut: async () => {},
}

function mountSection() {
  const i18n = createI18n({ legacy: false, locale: 'en', messages: { en, fr } })
  return mount(AvailableSubcontractors, {
    props: { projectId: 20 },
    global: { plugins: [i18n], provide: { [accountSessionKey as symbol]: session } },
  })
}

async function check(answer: () => Promise<Response>) {
  const fetchMock = vi.fn<typeof fetch>().mockImplementation(answer)
  vi.stubGlobal('fetch', fetchMock)
  const wrapper = mountSection()
  await wrapper.get('[data-test="check-availability"]').trigger('click')
  await flushPromises()
  return { wrapper, fetchMock }
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('AvailableSubcontractors', () => {
  it('asks the API for the project and lists the available Subcontractors in its order', async () => {
    const { wrapper, fetchMock } = await check(async () => Response.json([
      { id: 4, fullName: 'Alice Martin' },
      { id: 9, fullName: 'Zoé Tremblay' },
    ]))

    const [url, options] = fetchMock.mock.calls[0] ?? []
    expect(url).toBe('http://localhost:8080/api/projects/20/available-subcontractors')
    expect(options?.headers).toMatchObject({ Authorization: 'Bearer owner-token' })
    expect(wrapper.findAll('[data-test="available-subcontractor"]').map((item) => item.text()))
      .toEqual(['Alice Martin', 'Zoé Tremblay'])
  })

  it('says that nobody is available and that the project stays scheduled', async () => {
    const { wrapper } = await check(async () => Response.json([]))

    const notice = wrapper.get('[data-test="availability-none"]')
    expect(notice.text()).toContain(en.owner.projects.availability.none)
    expect(notice.text()).toContain(en.owner.projects.availability.noneHint)
  })

  it('explains a project without a booked time, and a server that cannot be reached', async () => {
    const booked = await check(async () => Response.json(
      { message: 'no booked time', code: 'installation.project.notAssignable' },
      { status: 409 },
    ))
    expect(booked.wrapper.get('[data-test="availability-error"]').text())
      .toBe(en.owner.projects.availability.notAssignable)

    const offline = await check(async () => { throw new TypeError('offline') })
    expect(offline.wrapper.get('[data-test="availability-error"]').text())
      .toBe(en.owner.projects.availability.network)
    expect(offline.wrapper.find('[data-test="available-subcontractor"]').exists()).toBe(false)
  })
})
