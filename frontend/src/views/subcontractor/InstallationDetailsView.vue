<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import EvaluationDecision from '@/components/EvaluationDecision.vue'
import FormField from '@/components/FormField.vue'
import SiteEvaluationStep from '@/components/SiteEvaluationStep.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationExit } from '@/composables/useSiteEvaluationExit'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import { hasMoreThanTwoDecimalPlaces, isValidDecimalNumber } from '@/utils/siteEvaluationDecimals'

const props = defineProps<{ siteEvaluationId: number }>()
const { t } = useI18n()
const router = useRouter()
const store = useSiteEvaluationStore()
const { evaluation, loading, loadError, unavailable } = useAssignedSiteEvaluation(() => props.siteEvaluationId)
const { pendingExit, exitEvaluation, keepWorking, discardAndExit } = useSiteEvaluationExit(
  () => props.siteEvaluationId, { isUnavailable: () => unavailable.value },
)

const form = ref<HTMLFormElement>()
const localFieldErrors = ref<Record<string, string>>({})
const fieldErrors = computed(() => ({ ...store.correction.installation, ...localFieldErrors.value }))
const fieldIds = { difficulty: 'evaluation-difficulty', hours: 'evaluation-hours', notes: 'evaluation-notes' }
const params = computed(() => ({ siteEvaluationId: props.siteEvaluationId }))
const surfacesRoute = computed(() => ({ name: 'subcontractor-surface-evaluation', params: params.value }))
const hasDraft = computed(() => store.siteEvaluationId === props.siteEvaluationId && store.windowMeasurements.length > 0)

function open() {
  if (!hasDraft.value) {
    void router.replace(surfacesRoute.value)
    return
  }
  void showFieldErrors()
}

watch(evaluation, (assigned) => { if (assigned) open() })

async function showFieldErrors(errors: Record<string, string> = {}) {
  localFieldErrors.value = errors
  await nextTick()
  form.value?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
}

function continueToReview() {
  const { difficulty, hours, notes } = store.installationInput
  const entered = hours.trim().replace(',', '.')
  const workHours = Number(entered)
  const errors: Record<string, string> = {}

  if (!entered) {
    errors.expectedWorkHours = 'required'
  } else if (!isValidDecimalNumber(entered)) {
    errors.expectedWorkHours = 'range'
  } else if (hasMoreThanTwoDecimalPlaces(entered)) {
    errors.expectedWorkHours = 'precision'
  } else if (!Number.isFinite(workHours) || workHours < 0.01 || workHours > 999.99) {
    errors.expectedWorkHours = 'range'
  }

  if ([...notes.trim()].length > 1000) {
    errors.siteNotes = 'length'
  }

  if (Object.keys(errors).length) {
    void showFieldErrors(errors)
    return
  }

  store.recordDetails(difficulty.trim(), workHours, notes.trim())

  void router.push({
    name: 'subcontractor-evaluation-review',
    params: params.value,
  })
}

function errorMessage(field: string) {
  const error = localFieldErrors.value[field]
  return error ? t(`surfaceEvaluation.installation.errors.${field}.${error}`) : store.correction.installation[field]
}
</script>

<template>
  <EvaluationDecision v-if="unavailable" kind="unavailable" />
  <EvaluationDecision v-else-if="pendingExit" kind="exit" @keep-working="keepWorking" @discard="discardAndExit" />
  <div v-show="!unavailable && !pendingExit" class="owner-main evaluation-page">
    <header>
      <h1>{{ t('surfaceEvaluation.title') }}</h1>
      <p>{{ t('surfaceEvaluation.installation.intro') }}</p>
    </header>
    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" />
    <StatusNotice v-else-if="loadError" :title="t(loadError)" tone="error">
      <RouterLink class="owner-button owner-button--secondary" :to="{ name: 'subcontractor-work' }">
        {{ t('surfaceEvaluation.backToWork') }}
      </RouterLink>
    </StatusNotice>
    <SiteEvaluationStep v-else-if="evaluation && hasDraft" :evaluation="evaluation" :step="t('surfaceEvaluation.installation.step')">
      <form ref="form" class="owner-card evaluation-card" aria-labelledby="installation-details-title" novalidate @submit.prevent="continueToReview">
        <h2 id="installation-details-title">{{ t('surfaceEvaluation.installation.title') }}</h2>
        <div class="installation-fields">
          <FormField :id="fieldIds.difficulty" :label="t('surfaceEvaluation.installation.difficulty')">
            <input :id="fieldIds.difficulty" v-model="store.installationInput.difficulty" type="text"
              :aria-label="t('surfaceEvaluation.installation.difficulty')">
          </FormField>
          <FormField :id="fieldIds.hours" :label="t('surfaceEvaluation.installation.hours')" required
            :hint="t('surfaceEvaluation.installation.hoursHint')" :error="errorMessage('expectedWorkHours')">
            <input :id="fieldIds.hours" v-model="store.installationInput.hours" type="text" inputmode="decimal" required
              :aria-label="t('surfaceEvaluation.installation.hours')"
              :aria-invalid="Boolean(fieldErrors.expectedWorkHours)"
              :aria-describedby="fieldErrors.expectedWorkHours ? 'evaluation-hours-hint evaluation-hours-error' : 'evaluation-hours-hint'">
          </FormField>
        </div>
        <FormField :id="fieldIds.notes" :label="t('surfaceEvaluation.installation.notes')" :error="errorMessage('siteNotes')">
          <textarea :id="fieldIds.notes" v-model="store.installationInput.notes" rows="1"
            :aria-label="t('surfaceEvaluation.installation.notes')" :aria-invalid="Boolean(fieldErrors.siteNotes)"
            :aria-describedby="fieldErrors.siteNotes ? 'evaluation-notes-error' : undefined" />
        </FormField>
        <div class="evaluation-actions">
          <button class="owner-button" type="submit"
            :class="{ 'evaluation-button--awaiting-input': !store.installationInput.hours.trim() }">
            {{ t('surfaceEvaluation.installation.review') }}
          </button>
          <RouterLink class="owner-button owner-button--secondary" :to="surfacesRoute">{{ t('surfaceEvaluation.back') }}</RouterLink>
          <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">{{ t('surfaceEvaluation.exit') }}</button>
        </div>
      </form>
    </SiteEvaluationStep>
  </div>
</template>