import { inject, nextTick, onScopeDispose, shallowRef } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRouter } from 'vue-router'
import type { RouteLocationNormalized } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

interface PendingExit {
  resolveNavigation?: (confirmed: boolean) => void
}

export function useSiteEvaluationExit(
  siteEvaluationId: () => number,
  { isUnavailable, hasUnconfirmedInput = () => false, isSaving = () => false }: {
    isUnavailable: () => boolean
    hasUnconfirmedInput?: () => boolean
    isSaving?: () => boolean
  },
) {
  const pendingExit = shallowRef<PendingExit | null>(null)
  const session = inject(accountSessionKey, null)
  const router = useRouter()
  const store = useSiteEvaluationStore()
  let restoreFocus: Element | null = null

  function requestExit(exit: PendingExit) {
    if (!pendingExit.value) restoreFocus = document.activeElement
    // Vue Router cancels a superseded navigation without moving browser history again.
    pendingExit.value?.resolveNavigation?.(true)
    pendingExit.value = exit
  }

  function exitEvaluation() {
    requestExit({})
  }

  async function keepWorking() {
    const previousFocus = restoreFocus
    restoreFocus = null
    pendingExit.value?.resolveNavigation?.(false)
    pendingExit.value = null
    await nextTick()
    if (previousFocus instanceof HTMLElement) previousFocus.focus()
  }

  function discardAndExit() {
    const exit = pendingExit.value
    if (!exit) return
    pendingExit.value = null
    restoreFocus = null
    store.discard(siteEvaluationId())
    if (exit.resolveNavigation) {
      exit.resolveNavigation(true)
      return
    }

    const workDetails = router.resolve({
      name: 'subcontractor-site-evaluation',
      params: { siteEvaluationId: siteEvaluationId() },
    })
    if (router.options.history.state.back === workDetails.fullPath) {
      router.back()
    } else {
      void router.replace(workDetails.fullPath)
    }
  }

  function confirmLeavingDraft(to: RouteLocationNormalized) {
    if (isUnavailable() || session?.account.value?.role !== 'SUBCONTRACTOR' || store.siteEvaluationId !== siteEvaluationId()) return
    if (isSaving()) return false
    const staysInEvaluation =
      Number(to.params.siteEvaluationId) === siteEvaluationId() &&
      to.meta.evaluationWorksheet === true
    if (staysInEvaluation || (!store.windowMeasurements.length && !hasUnconfirmedInput())) return

    return new Promise<boolean>((resolveNavigation) => requestExit({ resolveNavigation }))
  }

  onBeforeRouteLeave(confirmLeavingDraft)
  onBeforeRouteUpdate(confirmLeavingDraft)
  onScopeDispose(() => pendingExit.value?.resolveNavigation?.(true))
  return { pendingExit, exitEvaluation, keepWorking, discardAndExit }
}
