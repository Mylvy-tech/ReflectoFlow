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
  const session: AccountSession = {
    account: computed(() => {
      const current = account.value
      if (!isSignedIn.value || !current || current.userId !== userId.value) return null
      return { role: current.role, name: user.value?.fullName ?? '' }
    }),
    getToken: () => getToken.value(),
    signOut: () => signOut.value(),
  }

  async function linkSignedInSubcontractor(signal: AbortSignal) {
    try {
      const token = await session.getToken()
      if (token && !signal.aborted) await linkSubcontractorAccount(token, locale.value)
    } catch (error) {
      if (error instanceof ApiError && error.kind === 'not-found') return
      console.error('Could not link the signed-in Subcontractor.')
    }
  }

  watch(
    [isLoaded, isSignedIn, userId],
    async ([loaded, signedIn], _previous, onCleanup) => {
      clearAccount()
      accountLoading.value = false
      accountError.value = false
      if (!loaded || !signedIn) return

      const request = new AbortController()
      onCleanup(() => request.abort())
      accountLoading.value = true
      try {
        await loadAccount(request.signal)
        if (session.account.value?.role === 'SUBCONTRACTOR') await linkSignedInSubcontractor(request.signal)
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
