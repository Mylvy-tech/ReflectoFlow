<script setup lang="ts">
import { computed, inject, nextTick, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import FormField from '@/components/FormField.vue'
import RecordRow from '@/components/RecordRow.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import {
  assignSiteEvaluation,
  getNewQuoteRequest,
  listAssignableSubcontractors,
} from '@/services/siteEvaluationService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import type {
  AssignableSubcontractor,
  AssignedSiteEvaluation,
  SiteEvaluationField,
  SiteEvaluationFieldErrors,
  SiteEvaluationForm,
} from '@/types/siteEvaluation'
import { toLocalInputValue, validateSiteEvaluation } from '@/utils/validateSiteEvaluation'

const props = defineProps<{ quoteRequestId: string }>()
const session = inject(accountSessionKey, null)
const { t, te, d, locale } = useI18n()

const FIELDS: SiteEvaluationField[] = ['startsAt', 'subcontractorId']
const SUBCONTRACTOR_CONFLICTS = ['siteEvaluation.subcontractor.unavailable', 'siteEvaluation.subcontractor.notAssignable']

const form = ref<HTMLFormElement | null>(null)
const request = ref<NewQuoteRequest | null>(null)
const subcontractors = ref<AssignableSubcontractor[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const values = reactive<SiteEvaluationForm>({ subcontractorId: '', startsAt: '' })
const errors = ref<SiteEvaluationFieldErrors>({})
const saving = ref(false)
const requestError = ref<string | null>(null)
const assigned = ref<AssignedSiteEvaluation | null>(null)
const earliestStart = ref(toLocalInputValue(new Date()))

const address = computed(() => request.value && t('owner.newRequests.address', {
  street: request.value.street,
  city: request.value.city,
  province: request.value.province,
  postalCode: request.value.postalCode,
}))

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

watch(() => props.quoteRequestId, async (quoteRequestId, _previous, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  loading.value = true
  loadError.value = null
  assigned.value = null
  try {
    const token = await requireAccountToken(session)
    const [found, available] = await Promise.all([
      getNewQuoteRequest(quoteRequestId, token, locale.value),
      listAssignableSubcontractors(token, locale.value),
    ])
    if (!current) return
    request.value = found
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
      if (problem.code === 'siteEvaluation.quoteRequest.notNew') requestError.value = problem.code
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
  errors.value = validateSiteEvaluation(values, new Date())
  if (Object.keys(errors.value).length) {
    await focusFirstError()
    return
  }

  saving.value = true
  try {
    const token = await requireAccountToken(session)
    assigned.value = await assignSiteEvaluation(props.quoteRequestId, {
      subcontractorId: Number(values.subcontractorId),
      startsAt: new Date(values.startsAt).toISOString(),
    }, token, locale.value)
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
  <div class="owner-main assign-page">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }} · {{ t('owner.incoming') }}</p>
      <h1>{{ t('siteEvaluation.title') }}</h1>
    </div>

    <p v-if="loading" class="owner-card" role="status" data-test="assign-loading">
      {{ t('siteEvaluation.loading') }}
    </p>

    <template v-else-if="loadError">
      <p class="owner-request-error" role="alert" data-test="assign-load-error">{{ t(loadError) }}</p>
      <RouterLink :to="{ name: 'owner-new-quote-requests' }" class="owner-button owner-button--secondary">
        {{ t('siteEvaluation.backToRequests') }}
      </RouterLink>
    </template>

    <div v-else-if="request && assigned" class="assign-section" data-test="assign-success">
      <div class="owner-notice" role="status">
        <p class="notice-title">{{ t('siteEvaluation.assigned') }}</p>
        <p>{{ t('siteEvaluation.assignedHelp') }}</p>
      </div>
      <RecordRow :title="request.name" :status="t('siteEvaluation.scheduledStatus')">
        <p>{{ assigned.subcontractorName }}</p>
        <p>
          <time :datetime="assigned.startsAt">{{ d(new Date(assigned.startsAt), 'submittedAt') }}</time>
        </p>
        <p>{{ address }}</p>
      </RecordRow>
      <RouterLink :to="{ name: 'owner-new-quote-requests' }" class="owner-button" data-test="assign-back">
        {{ t('siteEvaluation.backToRequests') }}
      </RouterLink>
    </div>

    <template v-else-if="request">
      <RecordRow :title="request.name" :status="t(`form.projectTypes.${request.projectType}`)">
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
        <p class="instructions">{{ t('siteEvaluation.intro') }}</p>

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
            {{ t(saving ? 'siteEvaluation.saving' : 'siteEvaluation.submit') }}
          </button>
          <RouterLink :to="{ name: 'owner-new-quote-requests' }" class="owner-button owner-button--secondary">
            {{ t('siteEvaluation.cancel') }}
          </RouterLink>
        </div>
      </form>
    </template>
  </div>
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
