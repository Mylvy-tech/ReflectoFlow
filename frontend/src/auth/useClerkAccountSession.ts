import { useAuth, useUser } from '@clerk/vue'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useAccount } from '@/composables/useAccount'
import { ApiError } from '@/services/api'
import { linkSubcontractorAccount } from '@/services/subcontractorService'
import type { AccountSession } from './accountSession'

export function useClerkAccountSession() {
  const { isLoaded, isSignedIn, userId, getToken, signOut } = useAuth()
  const { user } = useUser()
  const { locale } = useI18n()
  const { account, loadAccount, clearAccount } = useAccount()
  const accountLoading = ref(false)
  const accountError = ref(false)
  let linked = true
  let denied: ApiError | undefined
  const session: AccountSession = {
    account: computed(() => {
      const current = account.value
      if (!isSignedIn.value || !current || current.userId !== userId.value) return null
      return { role: current.role, name: user.value?.fullName ?? '' }
    }),
    getToken: () => getToken.value(),
    signOut: () => signOut.value(),
    ensureLinked: async (retry = false) => {
      if (denied && !retry) throw denied
      if (!linked) await linkSignedInSubcontractor()
    },
  }

  async function linkSignedInSubcontractor() {
    const currentUser = userId.value
    denied = undefined
    linked = false
    const token = await session.getToken()
    if (currentUser !== userId.value || !token) throw new ApiError('permission')
    try {
      await linkSubcontractorAccount(token, locale.value)
      if (currentUser !== userId.value) return
      linked = true
    } catch (error) {
      if (currentUser !== userId.value) throw error
      if (error instanceof ApiError && error.kind === 'permission') denied = error
      linked = error instanceof ApiError && error.kind === 'not-found'
      if (!linked) throw error
    }
  }

  watch(
    [isLoaded, isSignedIn, userId],
    async ([loaded, signedIn], _previous, onCleanup) => {
      clearAccount()
      denied = undefined
      linked = true
      accountLoading.value = false
      accountError.value = false
      if (!loaded || !signedIn) return

      const request = new AbortController()
      onCleanup(() => request.abort())
      accountLoading.value = true
      try {
        await loadAccount(request.signal)
        if (!request.signal.aborted && session.account.value?.role === 'SUBCONTRACTOR') {
          await linkSignedInSubcontractor().catch((error) => {
            if (!request.signal.aborted && error !== denied) console.error('Could not link the signed-in Subcontractor.')
          })
        }
      } catch {
        if (!request.signal.aborted) {
          accountError.value = true
          console.error('Could not load the signed-in account.')
        }
      } finally {
        if (!request.signal.aborted) {
          accountLoading.value = false
        }
      }
    },
    { immediate: true },
  )

  return { session, isLoaded, isSignedIn, accountLoading, accountError }
}
