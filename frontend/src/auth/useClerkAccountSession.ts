import { useAuth, useUser } from '@clerk/vue'
import { computed, watch } from 'vue'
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
  const session: AccountSession = {
    account: computed(() => {
      const current = account.value
      if (!isSignedIn.value || !current || current.userId !== userId.value) return null
      return { role: current.role, name: user.value?.fullName ?? '' }
    }),
    getToken: () => getToken.value(),
    signOut: () => signOut.value(),
  }

  watch(
    [isLoaded, isSignedIn, userId],
    async ([loaded, signedIn], _previous, onCleanup) => {
      clearAccount()
      if (!loaded || !signedIn) return

      const request = new AbortController()
      onCleanup(() => request.abort())
      try {
        await loadAccount(request.signal)
      } catch {
        if (!request.signal.aborted) console.error('Could not load the signed-in account.')
        return
      }

      if (session.account.value?.role !== 'SUBCONTRACTOR' || request.signal.aborted) return
      try {
        const token = await session.getToken()
        if (token && !request.signal.aborted) await linkSubcontractorAccount(token, locale.value)
      } catch (error) {
        if (error instanceof ApiError && error.kind === 'not-found') return
        console.error('Could not link the signed-in Subcontractor.')
      }
    },
    { immediate: true },
  )

  return { session, isLoaded, isSignedIn }
}
