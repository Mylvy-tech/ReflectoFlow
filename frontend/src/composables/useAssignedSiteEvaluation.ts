import { inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey, type AccountSession } from '@/auth/accountSession'
import { ApiError, getJson, requireAccountToken } from '@/services/api'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import type { AssignedSiteEvaluation } from '@/types/surfaceEvaluation'

export function useAssignedSiteEvaluation(siteEvaluationId: () => number, { showCompleted = false } = {}) {
  const session: (AccountSession & { ensureLinked?: () => Promise<void> }) | null = inject(accountSessionKey, null)
  const store = useSiteEvaluationStore()
  const { locale } = useI18n()
  const evaluation = ref<AssignedSiteEvaluation | null>(null)
  const loading = ref(true)
  const loadError = ref<string>()
  const unavailable = ref(false)
  const noLongerAssigned = ref(false)

  watch(siteEvaluationId, async (id, _previousId, onCleanup) => {
    let current = true
    onCleanup(() => { current = false })
    evaluation.value = null
    loading.value = true
    loadError.value = undefined
    unavailable.value = false
    noLongerAssigned.value = false

    try {
      if (!Number.isSafeInteger(id) || id < 1 || id > 2_147_483_647) throw new ApiError('not-found')
      await session?.ensureLinked?.()
      const token = await requireAccountToken(session)
      const found = await getJson<AssignedSiteEvaluation>(`/api/site-evaluations/${id}`, locale.value, token)
      if (!current) return
      if (found.id !== id) throw new ApiError('not-found')
      if (found.status !== 'IN_PROGRESS') {
        store.discard(id)
        if (!showCompleted) {
          unavailable.value = true
          return
        }
      }

      evaluation.value = found
    } catch (error) {
      if (!current) return
      if (error instanceof ApiError && (error.kind === 'not-found' || error.kind === 'permission')) {
        // A token failure can be temporary. The assigned endpoint reports a lost assignment as not-found.
        if (error.kind === 'not-found') {
          store.discard(id)
          noLongerAssigned.value = true
        }
        unavailable.value = true
      } else if (error instanceof ApiError && error.kind === 'network') {
        loadError.value = 'surfaceEvaluation.load.network'
      } else {
        loadError.value = 'surfaceEvaluation.load.failed'
      }
    } finally {
      if (current) loading.value = false
    }
  }, { immediate: true })

  return { evaluation, loading, loadError, unavailable, noLongerAssigned }
}
