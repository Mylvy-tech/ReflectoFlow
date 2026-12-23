<script setup lang="ts">
import { computed, inject, nextTick, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import FormField from '@/components/FormField.vue'
import FormPage from '@/components/FormPage.vue'
import RecordRow from '@/components/RecordRow.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import {
  assignSiteEvaluation,
  changeSiteEvaluation,
  getNewQuoteRequest,
  getScheduledSiteEvaluation,
  listAssignableSubcontractors,
} from '@/services/siteEvaluationService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import type {
  AssignableSubcontractor,
  AssignedSiteEvaluation,
  ScheduledSiteEvaluation,
  SiteEvaluationField,
  SiteEvaluationFieldErrors,
  SiteEvaluationForm,
} from '@/types/siteEvaluation'
import { toLocalInputValue, validateSiteEvaluation } from '@/utils/validateSiteEvaluation'
import { formatAddress } from '@/utils/formatAddress'

const props = defineProps<{ quoteRequestId?: string, siteEvaluationId?: string }>()
const session = inject(accountSessionKey, null)
const { t, te, d, locale } = useI18n()

const FIELDS: SiteEvaluationField[] = ['startsAt', 'subcontractorId']
const SUBCONTRACTOR_CONFLICTS = ['siteEvaluation.subcontractor.unavailable', 'siteEvaluation.subcontractor.notAssignable']
const REQUEST_CONFLICTS = ['siteEvaluation.quoteRequest.notNew', 'siteEvaluation.notChangeable']

const form = ref<HTMLFormElement | null>(null)
const request = ref<NewQuoteRequest | null>(null)
const scheduled = ref<ScheduledSiteEvaluation | null>(null)
const subcontractors = ref<AssignableSubcontractor[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const values = reactive<SiteEvaluationForm>({ subcontractorId: '', startsAt: '' })
const errors = ref<SiteEvaluationFieldErrors>({})
const saving = ref(false)
const requestError = ref<string | null>(null)
const assigned = ref<AssignedSiteEvaluation | null>(null)
const earliestStart = ref(toLocalInputValue(new Date()))
const initialStartsAt = ref('')

const editing = computed(() => props.siteEvaluationId !== undefined)
const place = computed(() => request.value ?? scheduled.value)
const clientName = computed(() => request.value?.name ?? scheduled.value?.clientName ?? '')
const listRoute = computed(() => ({ name: editing.value ? 'owner-scheduled-evaluations' : 'owner-new-quote-requests' }))
const backLabel = computed(() => (editing.value ? 'siteEvaluation.backToScheduled' : 'siteEvaluation.backToRequests'))

const address = computed(() => place.value && formatAddress(t, place.value))

const subcontractorConflict = computed(() => {
  const code = errors.value.subcontractorId
  return code && SUBCONTRACTOR_CONFLICTS.includes(code) ? code : null
})

function loadErrorKey(error: unknown): string {
  if (error instanceof ApiError && error.kind === 'not-found') return 'siteEvaluation.errors.notFound'
  if (error instanceof ApiError && error.kind === 'permission') return 'siteEvaluation.errors.permission'
  if (error instanceof ApiError && error.kind === 'network') return 'siteEvaluation.errors.network'
  return 'siteEvaluation.errors.load'
}

async function loadSubject(token: string) {
  if (editing.value) {
    const found = await getScheduledSiteEvaluation(Number(props.siteEvaluationId), token, locale.value)
    return { scheduled: found, request: null }
  }
  return { scheduled: null, request: await getNewQuoteRequest(props.quoteRequestId ?? '', token, locale.value) }
}

watch(() => [props.quoteRequestId, props.siteEvaluationId], async (_ids, _previous, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  loading.value = true
  loadError.value = null
  assigned.value = null
  try {
    const token = await requireAccountToken(session)
    const [subject, available] = await Promise.all([
      loadSubject(token),
      listAssignableSubcontractors(token, locale.value),
    ])
    if (!current) return
    request.value = subject.request
    scheduled.value = subject.scheduled
    if (subject.scheduled) {
      values.subcontractorId = String(subject.scheduled.subcontractorId)
      values.startsAt = toLocalInputValue(new Date(subject.scheduled.startsAt))
      initialStartsAt.value = values.startsAt
    }
    subcontractors.value = available
  } catch (error) {
    if (current) loadError.value = loadErrorKey(error)
  } finally {
    if (current) loading.value = false
  }
}, { immediate: true })

function fieldError(field: SiteEvaluationField) {
  const code = errors.value[field]
  return code ? t(code) : undefined
}

async function focusFirstError() {
  await nextTick()
  const first = FIELDS.find((field) => errors.value[field])
  const control = first && form.value?.elements.namedItem(first)
  const input = control instanceof RadioNodeList ? control[0] : control
  if (input instanceof HTMLElement) input.focus()
}

function showRequestError(error: unknown) {
  if (error instanceof ApiError && error.kind === 'validation') {
    for (const problem of error.fieldErrors) {
      const field = FIELDS.find((name) => name === problem.field)
      if (field && problem.code && te(problem.code)) errors.value[field] = problem.code
      if (problem.code && REQUEST_CONFLICTS.includes(problem.code)) requestError.value = problem.code
    }
    if (Object.keys(errors.value).length || requestError.value) return
  }
  if (error instanceof ApiError && error.kind === 'permission') {
    requestError.value = 'siteEvaluation.errors.permission'
  } else if (error instanceof ApiError && error.kind === 'network') {
    requestError.value = 'siteEvaluation.errors.network'
  } else if (error instanceof ApiError && error.kind === 'not-found') {
    requestError.value = 'siteEvaluation.errors.notFound'
  } else {
    requestError.value = 'siteEvaluation.errors.save'
  }
}

async function submit() {
  if (saving.value) return
  requestError.value = null
  const now = new Date()
  const savedStart = scheduled.value?.startsAt
  const keptAppointment = savedStart && values.startsAt === initialStartsAt.value && new Date(savedStart) > now
    ? savedStart
    : undefined
  errors.value = validateSiteEvaluation({ ...values, startsAt: keptAppointment ?? values.startsAt }, now)
  if (Object.keys(errors.value).length) {
    await focusFirstError()
    return
  }

  saving.value = true
  try {
    const token = await requireAccountToken(session)
    const assignment = {
      subcontractorId: Number(values.subcontractorId),
      startsAt: keptAppointment ?? new Date(values.startsAt).toISOString(),
    }
    assigned.value = editing.value
      ? await changeSiteEvaluation(Number(props.siteEvaluationId), assignment, token, locale.value)
      : await assignSiteEvaluation(props.quoteRequestId ?? '', assignment, token, locale.value)
  } catch (error) {
    showRequestError(error)
    await focusFirstError()
  } finally {
    saving.value = false
    earliestStart.value = toLocalInputValue(new Date())
  }
}
</script>

<template>
  <!-- US-66: shared form layout (title above, everything else on a centered white card) -->
  <FormPage>
    <template #heading>
      <div class="owner-page-heading">
        <p>{{ t('owner.workspace') }} · {{ t(editing ? 'owner.scheduledEvaluations.title' : 'owner.incoming') }}</p>
        <h1>{{ t(editing ? 'siteEvaluation.editTitle' : 'siteEvaluation.title') }}</h1>
      </div>
    </template>

    <div class="assign-page assign-section">
    <p v-if="loading" role="status" data-test="assign-loading">
      {{ t('siteEvaluation.loading') }}
    </p>

    <template v-else-if="loadError">
      <p class="owner-request-error" role="alert" data-test="assign-load-error">{{ t(loadError) }}</p>
      <RouterLink :to="listRoute" class="owner-button owner-button--secondary">
        {{ t(backLabel) }}
      </RouterLink>
    </template>

    <div v-else-if="place && assigned" class="assign-section" data-test="assign-success">
      <div class="owner-notice" role="status">
        <p class="notice-title">{{ t(editing ? 'siteEvaluation.changed' : 'siteEvaluation.assigned') }}</p>
        <p>{{ t(editing ? 'siteEvaluation.changedHelp' : 'siteEvaluation.assignedHelp') }}</p>
      </div>
      <RecordRow :title="clientName" :status="t('siteEvaluation.scheduledStatus')">
        <p>{{ assigned.subcontractorName }}</p>
        <p>
          <time :datetime="assigned.startsAt">{{ d(new Date(assigned.startsAt), 'submittedAt') }}</time>
        </p>
        <p>{{ address }}</p>
      </RecordRow>
      <RouterLink :to="listRoute" class="owner-button" data-test="assign-back">
        {{ t(backLabel) }}
      </RouterLink>
    </div>

    <template v-else-if="place">
      <RecordRow v-if="scheduled" :title="clientName" :status="t('siteEvaluation.scheduledStatus')">
        <p data-test="assign-request-address">{{ address }}</p>
        <p data-test="assign-current">
          <i18n-t keypath="siteEvaluation.currentAssignment" scope="global">
            <template #subcontractor>{{ scheduled.subcontractorName }}</template>
            <template #date>
              <time :datetime="scheduled.startsAt">{{ d(new Date(scheduled.startsAt), 'submittedAt') }}</time>
            </template>
          </i18n-t>
        </p>
      </RecordRow>
      <RecordRow v-else-if="request" :title="clientName" :status="t(`form.projectTypes.${request.projectType}`)">
        <p data-test="assign-request-address">{{ address }}</p>
        <p>
          <i18n-t keypath="owner.newRequests.submittedAt" scope="global">
            <template #date>
              <time :datetime="request.requestedAt">{{ d(new Date(request.requestedAt), 'submittedAt') }}</time>
            </template>
          </i18n-t>
        </p>
      </RecordRow>

      <div
        v-if="subcontractors.length === 0"
        class="owner-notice owner-notice--warning"
        role="status"
        data-test="assign-no-subcontractor"
      >
        <p>{{ t('siteEvaluation.noSubcontractor') }}</p>
        <RouterLink :to="{ name: 'owner-add-subcontractor' }" class="owner-button owner-button--secondary">
          {{ t('owner.add.title') }}
        </RouterLink>
      </div>

      <form v-else ref="form" class="assign-section" novalidate @submit.prevent="submit">
        <p class="instructions">{{ t(editing ? 'siteEvaluation.editIntro' : 'siteEvaluation.intro') }}</p>

        <section class="assign-section" aria-labelledby="starts-at-title">
          <h2 id="starts-at-title">{{ t('siteEvaluation.startsAtSection') }}</h2>
          <div class="date-field">
            <FormField
              id="startsAt"
              :label="t('siteEvaluation.startsAtLabel')"
              :hint="errors.startsAt ? undefined : t('siteEvaluation.startsAtHint')"
              :error="fieldError('startsAt')"
              required
            >
              <input
                id="startsAt"
                v-model="values.startsAt"
                name="startsAt"
                type="datetime-local"
                :min="earliestStart"
                :aria-invalid="errors.startsAt ? true : undefined"
                :aria-describedby="errors.startsAt ? 'startsAt-error' : 'startsAt-hint'"
                :disabled="saving"
                required
              />
            </FormField>
          </div>
        </section>

        <fieldset class="assign-section" :class="{ 'has-error': !!errors.subcontractorId && !subcontractorConflict }">
          <legend>
            <h2>{{ t('siteEvaluation.subcontractorLabel') }}</h2>
          </legend>

          <div
            v-if="subcontractorConflict"
            id="subcontractorId-error"
            class="owner-notice owner-notice--warning"
            role="alert"
          >
            <p class="notice-title">{{ t('siteEvaluation.conflictTitle') }}</p>
            <p>{{ t(subcontractorConflict) }}</p>
          </div>
          <p v-else-if="errors.subcontractorId" id="subcontractorId-error" class="field-error" role="alert">
            {{ fieldError('subcontractorId') }}
          </p>

          <div class="choices">
            <label
              v-for="subcontractor in subcontractors"
              :key="subcontractor.id"
              class="choice"
              :class="{ selected: values.subcontractorId === String(subcontractor.id) }"
            >
              <input
                v-model="values.subcontractorId"
                type="radio"
                name="subcontractorId"
                :value="String(subcontractor.id)"
                :aria-describedby="errors.subcontractorId ? 'subcontractorId-error' : undefined"
                :disabled="saving"
                required
              />
              <span>{{ subcontractor.fullName }}</span>
            </label>
          </div>
        </fieldset>

        <p v-if="requestError" class="owner-request-error" role="alert" data-test="assign-error">
          {{ t(requestError) }}
        </p>

        <div class="form-actions">
          <button type="submit" class="owner-button" :disabled="saving" :aria-busy="saving">
            {{ t(saving ? 'siteEvaluation.saving' : editing ? 'siteEvaluation.saveChanges' : 'siteEvaluation.submit') }}
          </button>
          <RouterLink :to="listRoute" class="owner-button owner-button--secondary">
            {{ t('siteEvaluation.cancel') }}
          </RouterLink>
        </div>
      </form>
    </template>
    </div>
  </FormPage>
</template>

<style scoped>
.assign-section {
  display: grid;
  gap: var(--space-16);
}

.assign-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

fieldset {
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}

legend {
  margin-bottom: var(--space-16);
  padding: 0;
}

.instructions {
  color: var(--color-text-muted);
}

.notice-title {
  color: var(--color-heading);
  font-weight: 600;
}

.date-field {
  width: min(628px, 100%);
}

.date-field input {
  min-height: 51px;
}

.field-error {
  color: var(--color-error);
  font-size: var(--font-size-small);
}

.choices {
  display: grid;
  gap: var(--space-16);
}

.choice {
  display: flex;
  align-items: center;
  gap: var(--space-12);
  min-height: 58px;
  padding: var(--space-12) var(--space-16);
  border: 1px solid var(--color-border-hover);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-heading);
  cursor: pointer;
}

.choice input {
  width: 18px;
  height: 18px;
  margin: 0;
  accent-color: var(--color-brand);
}

.choice.selected {
  border: 2px solid var(--color-heading);
  background: var(--color-success-background);
}

.choice:has(input:focus-visible) {
  outline: 2px solid var(--color-heading);
  outline-offset: 2px;
}

.has-error .choice {
  border-color: var(--color-error);
}

.form-actions {
  display: grid;
  gap: var(--space-24);
}

.form-actions .owner-button,
.assign-section > .owner-button {
  width: min(420px, 100%);
}
</style>
