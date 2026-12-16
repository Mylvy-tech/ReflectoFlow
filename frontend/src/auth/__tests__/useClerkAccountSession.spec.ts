import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { defineComponent, ref } from 'vue'
import { createI18n } from 'vue-i18n'

import { useClerkAccountSession } from '../useClerkAccountSession'
import { useAccount } from '@/composables/useAccount'
import { ApiError } from '@/services/api'
import { linkSubcontractorAccount } from '@/services/subcontractorService'

// A fake Clerk: each test sets who is signed in
const clerk = {
  isLoaded: ref(true),
  isSignedIn: ref(true),
  userId: ref('user_1'),
  getToken: ref(vi.fn<() => Promise<string | null>>()),
  signOut: ref(vi.fn<() => Promise<void>>()),
}
const fullName = ref<string | null>('Rida Ben Ali')
vi.mock('@clerk/vue', () => ({
  useAuth: () => clerk,
  useUser: () => ({ user: ref({ fullName: fullName.value }) }),
}))

// The API calls are replaced
const loadAccount = vi.fn<(signal?: AbortSignal) => Promise<void>>()
vi.mock('@/composables/useAccount', async (importOriginal) => {
  const real = await importOriginal<typeof import('@/composables/useAccount')>()
  return { useAccount: () => ({ ...real.useAccount(), loadAccount }) }
})
vi.mock('@/services/subcontractorService', () => ({
  linkSubcontractorAccount: vi.fn<typeof linkSubcontractorAccount>(),
}))
const linkMock = vi.mocked(linkSubcontractorAccount)

// The API answers "you are this user, with this role"
function apiSays(userId: string, role: 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR') {
  loadAccount.mockImplementation(async () => {
    useAccount().account.value = { userId, role }
  })
}

// The code uses useI18n, so it must run inside a component
async function startSession() {
  let result!: ReturnType<typeof useClerkAccountSession>
  const Host = defineComponent({
    setup() {
      result = useClerkAccountSession()
      return () => null
    },
  })
  const i18n = createI18n({ legacy: false, locale: 'fr', messages: { fr: {}, en: {} } })
  mount(Host, { global: { plugins: [i18n] } })
  await flushPromises() // wait for the account to load
  return result
}

describe('useClerkAccountSession', () => {
  beforeEach(() => {
    clerk.isLoaded.value = true
    clerk.isSignedIn.value = true
    clerk.userId.value = 'user_1'
    clerk.getToken.value = vi.fn<() => Promise<string | null>>().mockResolvedValue('session-token')
    clerk.signOut.value = vi.fn<() => Promise<void>>().mockResolvedValue()
    loadAccount.mockReset()
    linkMock.mockReset()
    vi.spyOn(console, 'error').mockImplementation(() => {})
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  // Fails if the role from the API or the name from Clerk is not given to the pages
  it('gives the role from the API and the name from Clerk', async () => {
    apiSays('user_1', 'OWNER')

    const { session, accountLoading, accountError } = await startSession()

    expect(session.account.value).toEqual({ role: 'OWNER', name: 'Rida Ben Ali' })
    expect(accountLoading.value).toBe(false)
    expect(accountError.value).toBe(false)
    expect(linkMock).not.toHaveBeenCalled() // only Subcontractors are linked
  })

  // Fails if an account loaded for another Clerk user is used (a role leaking between users)
  it('gives no account when the API answer is for another user', async () => {
    apiSays('user_2', 'OWNER')

    const { session } = await startSession()

    expect(session.account.value).toBeNull()
  })

  // Fails if the account is loaded before Clerk knows someone is signed in
  it('loads nothing when nobody is signed in', async () => {
    clerk.isSignedIn.value = false

    const { session } = await startSession()

    expect(loadAccount).not.toHaveBeenCalled()
    expect(session.account.value).toBeNull()
  })

  // Fails if a failed account load is hidden (the app would wait forever)
  it('reports an error when the account cannot be loaded', async () => {
    loadAccount.mockRejectedValue(new Error('500'))

    const { accountError, accountLoading } = await startSession()

    expect(accountError.value).toBe(true)
    expect(accountLoading.value).toBe(false)
  })

  // Fails if a signed-in Subcontractor is not linked to their invitation
  it('links a signed-in Subcontractor to their invitation with the session token', async () => {
    apiSays('user_1', 'SUBCONTRACTOR')
    linkMock.mockResolvedValue({ id: 12, accountLinked: true })

    await startSession()

    expect(linkMock).toHaveBeenCalledWith('session-token', 'fr')
    expect(console.error).not.toHaveBeenCalled()
  })

  it('keeps the account loading until the Subcontractor is linked', async () => {
    apiSays('user_1', 'SUBCONTRACTOR')
    let finishLink!: () => void
    linkMock.mockReturnValue(new Promise((resolve) => { finishLink = () => resolve({ accountLinked: true }) }))

    const { session, accountLoading } = await startSession()

    expect(linkMock).toHaveBeenCalledOnce()
    expect(accountLoading.value).toBe(true)

    finishLink()
    await flushPromises()

    expect(accountLoading.value).toBe(false)
    expect(session.account.value?.role).toBe('SUBCONTRACTOR')
  })

  it('reuses a denied link until the subcontractor explicitly retries', async () => {
    apiSays('user_1', 'SUBCONTRACTOR')
    const denied = new ApiError('permission')
    linkMock.mockRejectedValueOnce(denied).mockResolvedValueOnce({ accountLinked: true })
    const { session } = await startSession()
    await expect(session.ensureLinked?.()).rejects.toBe(denied)
    await expect(session.ensureLinked?.()).rejects.toBe(denied)
    expect(linkMock).toHaveBeenCalledOnce()
    await session.ensureLinked?.(true)
    await session.ensureLinked?.()
    expect(linkMock).toHaveBeenCalledTimes(2)
  })

  it('links again when the portal asks after a temporary failure', async () => {
    apiSays('user_1', 'SUBCONTRACTOR')
    linkMock.mockRejectedValueOnce(new ApiError('network')).mockResolvedValueOnce({ accountLinked: true })

    const { session, accountLoading, accountError } = await startSession()

    expect(accountLoading.value).toBe(false)
    expect(accountError.value).toBe(false)
    await session.ensureLinked?.()
    await session.ensureLinked?.()

    expect(linkMock).toHaveBeenCalledTimes(2)
  })

  // Fails if "no invitation for this person" is logged as an error, or a real error is not logged
  it.each([
    [new ApiError('not-found'), 0],
    [new ApiError('server'), 1],
  ])('handles a failed link (%s)', async (error, errorLogs) => {
    apiSays('user_1', 'SUBCONTRACTOR')
    linkMock.mockRejectedValue(error)

    await startSession()

    expect(console.error).toHaveBeenCalledTimes(errorLogs)
  })

  // Fails if the session does not use Clerk's token and sign-out
  it("uses Clerk's token and sign-out", async () => {
    apiSays('user_1', 'OWNER')
    const { session } = await startSession()

    await expect(session.getToken()).resolves.toBe('session-token')
    await session.signOut()

    expect(clerk.signOut.value).toHaveBeenCalledTimes(1)
  })
})
