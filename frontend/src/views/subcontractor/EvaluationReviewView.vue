<script setup lang="ts">
import { computed, inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import EvaluationDecision from '@/components/EvaluationDecision.vue'
import RecordedSurfaceList from '@/components/RecordedSurfaceList.vue'
import SiteEvaluationStep from '@/components/SiteEvaluationStep.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationExit } from '@/composables/useSiteEvaluationExit'
import { ApiError } from '@/services/api'
import { SiteEvaluationApiService } from '@/services/siteEvaluationApiService'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

const props = defineProps<{ siteEvaluationId: number }>()
const { locale, n, t } = useI18n()
const router = useRouter()
const store = useSiteEvaluationStore()
const session = inject(accountSessionKey, null)
const { evaluation, loading, loadError, unavailable } = useAssignedSiteEvaluation(() => props.siteEvaluationId)
const submitting = ref(false)
const { pendingExit, exitEvaluation, keepWorking, discardAndExit } = useSiteEvaluationExit(
  () => props.siteEvaluationId, { isUnavailable: () => unavailable.value, isSaving: () => submitting.value },
)

const saveError = ref<'saveError' | 'offline'>()
const state = computed(() => submitting.value ? 'saving' : saveError.value)
const noticeTone = { saving: 'info', saveError: 'error', offline: 'warning' } as const
const params = computed(() => ({ siteEvaluationId: props.siteEvaluationId }))
const detailsRoute = computed(() => ({ name: 'subcontractor-installation-details', params: params.value }))
const surfacesRoute = computed(() => ({ name: 'subcontractor-surface-evaluation', params: params.value }))

function open() {
  if (store.siteEvaluationId !== props.siteEvaluationId || !store.windowMeasurements.length) {
    void router.replace(surfacesRoute.value)
  } else if (!store.details) {
    void router.replace(detailsRoute.value)
  }
}

watch(evaluation, (assigned) => { if (assigned) open() })

async function submitEvaluation() {
  if (submitting.value || !store.details) return
  submitting.value = true
  saveError.value = undefined
  const id = props.siteEvaluationId
  const api = new SiteEvaluationApiService(session, locale.value)
  try {
    const result = await store.submit(api)
    if (!result) return
    submitting.value = false
    await router.replace(router.hasRoute('subcontractor-evaluation-result')
      ? { name: 'subcontractor-evaluation-result', params: params.value }
      : { name: 'subcontractor-work' })
  } catch (error) {
    if (error instanceof ApiError && error.kind === 'validation' && error.fieldErrors.length > 0) {
      submitting.value = false
      const surfaceFields = store.correction.missingSurfaces || store.correction.surfaces.size > 0
      await router.push(surfaceFields ? surfacesRoute.value : detailsRoute.value)
    } else if (error instanceof ApiError && error.kind === 'not-found') {
      submitting.value = false
      await checkAvailability(api, id)
    } else {
      showSaveError(error)
    }
  } finally {
    submitting.value = false
  }
}

async function checkAvailability(api: SiteEvaluationApiService, id: number) {
  try {
    const current = await api.open(id)
    if (store.siteEvaluationId !== id) return
    if (current.status === 'COMPLETED') {
      store.discard(id)
      await router.replace({ name: 'subcontractor-site-evaluation', params: { siteEvaluationId: id } })
    } else {
      showSaveError()
    }
  } catch (error) {
    if (store.siteEvaluationId !== id) return
    if (error instanceof ApiError && error.kind === 'not-found') {
      store.discard(id)
      unavailable.value = true
    } else {
      showSaveError(error)
    }
  }
}

function showSaveError(error?: unknown) {
  saveError.value = error instanceof ApiError && error.kind === 'network' ? 'offline' : 'saveError'
}
</script>

<template>
  <EvaluationDecision v-if="unavailable" kind="unavailable" />
  <EvaluationDecision v-else-if="pendingExit" kind="exit" @keep-working="keepWorking" @discard="discardAndExit" />
  <div v-show="!unavailable && !pendingExit" class="owner-main evaluation-page">
    <header>
      <h1>{{ t(state ? `surfaceEvaluation.review.${state}.title` : 'surfaceEvaluation.review.title') }}</h1>
      <p>{{ t(state ? `surfaceEvaluation.review.${state}.intro` : 'surfaceEvaluation.review.intro') }}</p>
    </header>
    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" />
    <StatusNotice v-else-if="loadError" :title="t(loadError)" tone="error">
      <RouterLink class="owner-button owner-button--secondary" :to="{ name: 'subcontractor-work' }">
        {{ t('surfaceEvaluation.backToWork') }}
      </RouterLink>
    </StatusNotice>
    <SiteEvaluationStep v-else-if="evaluation && store.details" :evaluation="evaluation"
      :step="state ? undefined : t('surfaceEvaluation.review.step')">
      <section v-if="state" class="owner-card evaluation-card">
        <p class="owner-badge evaluation-progress-badge">
          {{ t(submitting ? 'surfaceEvaluation.review.inProgress' : 'surfaceEvaluation.review.saveUnconfirmed') }}
        </p>
        <dl class="evaluation-reference">
          <dt>{{ t('surfaceEvaluation.review.evaluation') }}</dt>
          <dd>{{ t('surfaceEvaluation.request', { id: evaluation.quoteRequestId }) }}</dd>
        </dl>
        <StatusNotice
          :title="t(`surfaceEvaluation.review.${state}.messageTitle`)"
          :message="t(`surfaceEvaluation.review.${state}.message`)"
          :tone="noticeTone[state]"
        />
        <div v-if="saveError && !submitting" class="evaluation-actions">
          <button class="owner-button" type="button" @click="submitEvaluation">{{ t('surfaceEvaluation.review.retry') }}</button>
          <button class="owner-button owner-button--secondary" type="button" @click="saveError = undefined">
            {{ t('surfaceEvaluation.review.reviewEntries') }}
          </button>
          <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">{{ t('surfaceEvaluation.exit') }}</button>
        </div>
      </section>
      <section v-if="!submitting" class="owner-card evaluation-card" aria-labelledby="review-findings">
        <h2 id="review-findings">{{ t('surfaceEvaluation.review.findings') }}</h2>
        <RecordedSurfaceList :surfaces="store.windowMeasurements" />
        <section class="evaluation-review-details" aria-labelledby="review-installation">
          <h3 id="review-installation">{{ t('surfaceEvaluation.installation.title') }}</h3>
          <dl>
            <div v-if="store.details.installationDifficulty">
              <dt>{{ t('surfaceEvaluation.installation.difficulty') }}</dt>
              <dd>{{ store.details.installationDifficulty }}</dd>
            </div>
            <div>
              <dt>{{ t('surfaceEvaluation.installation.hours') }}</dt>
              <dd>{{ n(store.details.expectedWorkHours, { maximumSignificantDigits: 21 }) }} h</dd>
            </div>
            <div v-if="store.details.siteNotes">
              <dt>{{ t('surfaceEvaluation.installation.notes') }}</dt>
              <dd>{{ store.details.siteNotes }}</dd>
            </div>
          </dl>
        </section>
        <p v-if="!state" class="evaluation-review-hint">{{ t('surfaceEvaluation.review.calculation') }}</p>
        <div v-if="!state" class="evaluation-actions evaluation-actions--review">
          <button class="owner-button" type="button" @click="submitEvaluation">
            {{ t('surfaceEvaluation.review.submit') }}
          </button>
          <RouterLink class="owner-button owner-button--secondary" :to="detailsRoute">
            {{ t('surfaceEvaluation.review.editDetails') }}
          </RouterLink>
          <RouterLink class="owner-button owner-button--secondary" :to="surfacesRoute">
            {{ t('surfaceEvaluation.review.editSurfaces') }}
          </RouterLink>
          <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">
            {{ t('surfaceEvaluation.exit') }}
          </button>
        </div>
      </section>
    </SiteEvaluationStep>
  </div>
</template>