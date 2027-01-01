import { flushPromises, mount } from '@vue/test-utils'
import { shallowRef } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Account, accountSessionKey } from '@/auth/accountSession'
import { i18n } from '@/i18n'
import en from '@/i18n/en.json'
import { ApiError } from '@/services/api'
import {
  addAvailability,
  listMyAvailabilities,
  removeAvailability,
} from '@/services/subcontractorAvailabilityService'
import type { SubcontractorAvailability } from '@/types/subcontractorAvailability'
import SubcontractorAvailabilityView from '../SubcontractorAvailabilityView.vue'

vi.mock('@/services/subcontractorAvailabilityService', () => ({
  listMyAvailabilities: vi.fn<typeof listMyAvailabilities>(),
  addAvailability: vi.fn<typeof addAvailability>(),
  removeAvailability: vi.fn<typeof removeAvailability>(),
}))

const listMock = vi.mocked(listMyAvailabilities)
const addMock = vi.mocked(addAvailability)
const removeMock = vi.mocked(removeAvailability)

const later: SubcontractorAvailability = { id: 2, startsAt: '2099-01-16T13:00:00Z', endsAt: '2099-01-16T17:00:00Z' }
const sooner: SubcontractorAvailability = { id: 3, startsAt: '2099-01-15T14:00:00Z', endsAt: '2099-01-15T16:00:00Z' }
const subcontractor: Account = { role: 'SUBCONTRACTOR', name: 'Camille Martin' }

async function mountView() {
  const wrapper = mount(SubcontractorAvailabilityView, {
    attachTo: document.body,
    global: {
      plugins: [i18n],
      provide: {
        [accountSessionKey as symbol]: {
          account: shallowRef(subcontractor),
          getToken: async () => 'sub-token',
          signOut: async () => {},
        },
      },
    },
  })
  await flushPromises()
  return wrapper
}

async function fillSlot(wrapper: Awaited<ReturnType<typeof mountView>>, date: string, start: string, end: string) {
  await wrapper.get('input[name="date"]').setValue(date)
  await wrapper.get('input[name="startTime"]').setValue(start)
  await wrapper.get('input[name="endTime"]').setValue(end)
  await wrapper.get('form').trigger('submit')
  await flushPromises()
}

describe('SubcontractorAvailabilityView', () => {
  beforeEach(() => {
    i18n.global.locale.value = 'en'
    listMock.mockResolvedValue({ timeZone: 'America/Toronto', availabilities: [later] })
  })

  afterEach(() => {
    vi.clearAllMocks()
    document.body.innerHTML = ''
  })

  it('shows an empty state when no availability was added', async () => {
    listMock.mockResolvedValue({ timeZone: 'America/Toronto', availabilities: [] })

    const wrapper = await mountView()

    expect(listMock).toHaveBeenCalledWith('sub-token', 'en')
    expect(wrapper.get('[data-test="availability-empty"]').text()).toBe(en.availability.empty)
  })

  it('saves a valid slot and lists it in start order', async () => {
    addMock.mockResolvedValue(sooner)
    const wrapper = await mountView()

    await fillSlot(wrapper, '2099-01-15', '09:00', '11:00')

    expect(addMock).toHaveBeenCalledWith(
      { date: '2099-01-15', startTime: '09:00', endTime: '11:00' },
      'sub-token',
      'en',
    )
    const items = wrapper.findAll('[data-test="availability-item"]')
    expect(items.map((item) => item.get('time').attributes('datetime'))).toEqual([sooner.startsAt, later.startsAt])
    expect(wrapper.get<HTMLInputElement>('input[name="date"]').element.value).toBe('')
  })

  it('shows the error and does not call the API when the end is before the start', async () => {
    const wrapper = await mountView()

    await fillSlot(wrapper, '2099-01-15', '11:00', '09:00')

    expect(addMock).not.toHaveBeenCalled()
    expect(wrapper.get('#availability-endTime-error').text()).toBe(en.availability.endTime.beforeStart)
    expect(document.activeElement).toBe(wrapper.get('input[name="endTime"]').element)
  })

  it('shows the field message of the API and keeps the list unchanged', async () => {
    const message = 'Choose today or a later date.'
    addMock.mockRejectedValue(new ApiError('validation', [{ field: 'date', message }]))
    const wrapper = await mountView()

    await fillSlot(wrapper, '2099-01-15', '09:00', '11:00')

    expect(wrapper.get('#availability-date-error').text()).toBe(message)
    expect(wrapper.findAll('[data-test="availability-item"]')).toHaveLength(1)
  })

  it('removes a slot, and reports a removal that failed', async () => {
    listMock.mockResolvedValue({ timeZone: 'America/Toronto', availabilities: [sooner, later] })
    removeMock.mockRejectedValueOnce(new ApiError('server')).mockResolvedValueOnce(undefined)
    const wrapper = await mountView()

    await wrapper.get('[data-test="availability-remove"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-test="availability-remove-error"]').text()).toBe(en.availability.errors.remove)
    expect(wrapper.findAll('[data-test="availability-item"]')).toHaveLength(2)

    await wrapper.get('[data-test="availability-remove"]').trigger('click')
    await flushPromises()
    expect(removeMock).toHaveBeenLastCalledWith(sooner.id, 'sub-token', 'en')
    expect(wrapper.findAll('[data-test="availability-item"]')).toHaveLength(1)
  })
})
