<script setup lang="ts">
import {nextTick, reactive, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {RouterLink} from 'vue-router'
import FormField from '@/components/FormField.vue'
import {ApiError, createQuoteRequest} from '@/services/quoteRequestService'
import type {
  QuoteRequestForm,
  QuoteRequestResponse,
} from '@/types/quoteRequest'
import {
  buildPayload,
  FIELD_ORDER,
  validateQuoteRequest,
} from '@/utils/validateQuoteRequest'

const {t, locale} = useI18n()

const PROJECT_TYPES = [
  'RESIDENTIAL',
  'COMMERCIAL',
  'OFFICE',
  'CONDO_APARTMENT',
  'OTHER',
]

const OBJECTIVES = [
  'PRIVACY',
  'HEAT',
  'UV',
  'GLARE',
  'APPEARANCE',
  'SECURITY',
]

const PROVINCES = [
  'AB',
  'BC',
  'MB',
  'NB',
  'NL',
  'NS',
  'NT',
  'NU',
  'ON',
  'PE',
  'QC',
  'SK',
  'YT',
]

const IMPORTANCE_LEVELS = ['1', '2', '3', '4', '5']
const confirmationTitle = ref<HTMLElement | null>(null)

function emptyForm(): QuoteRequestForm {
  return {
    name: '',
    email: '',
    phone: '',
    street: '',
    city: '',
    province: '',
    postalCode: '',
    projectType: '',
    requestedWindowCount: '',
    mainObjective: '',
    desiredFilm: '',
    privacyImportance: '',
    projectDescription: '',
  }
}

const form = reactive<QuoteRequestForm>(emptyForm())

const errorKeys = reactive<Record<string, string>>({})
const serverMessages = reactive<Record<string, string>>({})

const submitting = ref(false)
const generalError = ref('')
const confirmation = ref<QuoteRequestResponse | null>(null)
const formElement = ref<HTMLFormElement | null>(null)

function errorFor(field: string): string {
  const key = errorKeys[field]

  if (key) {
    return t(key)
  }

  return serverMessages[field] ?? ''
}

function describedBy(field: string, hasHint = false): string | undefined {
  const ids: string[] = []

  if (hasHint) {
    ids.push(`field-${field}-hint`)
  }

  if (errorFor(field)) {
    ids.push(`field-${field}-error`)
  }

  return ids.length > 0 ? ids.join(' ') : undefined
}

function clearError(field: string) {
  delete errorKeys[field]
  delete serverMessages[field]
}

function clearAllErrors() {
  Object.keys(errorKeys).forEach(clearError)
  Object.keys(serverMessages).forEach(clearError)
  generalError.value = ''
}

watch(
    () => ({...form}),
    (newForm, oldForm) => {
      for (const field of FIELD_ORDER) {
        const key = field as keyof QuoteRequestForm

        if (newForm[key] !== oldForm[key]) {
          clearError(field)
        }
      }
    },
)

async function focusFirstError() {
  await nextTick()

  const firstField = FIELD_ORDER.find((field) => errorFor(field) !== '')

  if (firstField) {
    formElement.value
        ?.querySelector<HTMLElement>(`#field-${firstField}`)
        ?.focus()
  }
}

async function showApiError(error: unknown) {
  if (error instanceof ApiError && error.kind === 'validation') {
    for (const fieldError of error.fieldErrors) {
      if (FIELD_ORDER.includes(fieldError.field)) {
        serverMessages[fieldError.field] = fieldError.message
      }
    }

    if (Object.keys(serverMessages).length > 0) {
      await focusFirstError()
      return
    }
  }

  generalError.value =
      error instanceof ApiError && error.kind === 'network'
          ? 'errors.network'
          : 'errors.server'
}

async function submit() {
  if (submitting.value) {
    return
  }

  clearAllErrors()

  const errors = validateQuoteRequest(form)
  Object.assign(errorKeys, errors)

  if (Object.keys(errors).length > 0) {
    await focusFirstError()
    return
  }

  submitting.value = true

  try {
    confirmation.value = await createQuoteRequest(
        buildPayload(form),
        locale.value,
    )
    await nextTick()
    confirmationTitle.value?.focus()
    // US-63: the page is now shorter than the form was. On a phone the browser can stay
    // scrolled down near the footer, so bring the confirmation into view.
    // (jsdom has no scrollIntoView, hence the ?.)
    confirmationTitle.value?.scrollIntoView?.({ block: 'start' })

  } catch (error) {
    await showApiError(error)
  } finally {
    submitting.value = false
  }
}

function startNewRequest() {
  Object.assign(form, emptyForm())
  clearAllErrors()
  confirmation.value = null
}
</script>

<template>
  <main class="quote-request">
    <!-- US-63: a clear way back to the home page -->
    <RouterLink to="/" class="back-home" data-test="back-home">
      <span aria-hidden="true">←</span>
      {{ t('form.backHome') }}
    </RouterLink>

    <section
        v-if="confirmation"
        class="confirmation"
        role="status"
        aria-labelledby="confirmation-title"
    >
      <div class="confirmation-accent" aria-hidden="true"></div>

      <h1
          id="confirmation-title"
          ref="confirmationTitle"
          tabindex="-1"
      >
        {{ t('confirmation.title') }}
      </h1>

      <p class="confirmation-message">
        {{ t('confirmation.message') }}
      </p>

      <!-- US-27: the tracking link is sent by email -->
      <p class="confirmation-message" data-test="tracking-email-notice">
        {{ t('confirmation.trackingEmail') }}
      </p>

      <p class="confirmation-reference">
        <span>{{ t('confirmation.reference') }}</span>
        <strong data-test="reference">
          {{ confirmation.quoteRequestId }}
        </strong>
      </p>

      <button
          type="button"
          data-test="new-request"
          @click="startNewRequest"
      >
        {{ t('confirmation.newRequest') }}
      </button>
    </section>

    <form
        v-else
        ref="formElement"
        novalidate
        :aria-busy="submitting"
        @submit.prevent="submit"
    >
      <div class="form-heading">
        <div class="heading-accent" aria-hidden="true"></div>

        <h1>{{ t('form.title') }}</h1>

        <p class="form-intro">
          {{ t('form.intro') }}
        </p>
      </div>


      <fieldset>
        <legend>{{ t('form.sections.contact') }}</legend>

        <div class="fields-grid">
          <FormField
              id="field-name"
              class="full-width"
              :label="t('form.fields.name')"
              required
              :error="errorFor('name')"
          >
            <input
                id="field-name"
                v-model="form.name"
                type="text"
                autocomplete="name"
                required
                :aria-invalid="errorFor('name') !== ''"
                :aria-describedby="describedBy('name')"
            />
          </FormField>

          <FormField
              id="field-email"
              :label="t('form.fields.email')"
              required
              :error="errorFor('email')"
          >
            <input
                id="field-email"
                v-model="form.email"
                type="text"
                inputmode="email"
                autocomplete="email"
                required
                :aria-invalid="errorFor('email') !== ''"
                :aria-describedby="describedBy('email')"
            />
          </FormField>

          <FormField
              id="field-phone"
              :label="t('form.fields.phone')"
              required
              :hint="t('form.hints.phone')"
              :error="errorFor('phone')"
          >
            <input
                id="field-phone"
                v-model="form.phone"
                type="text"
                inputmode="tel"
                autocomplete="tel"
                required
                :aria-invalid="errorFor('phone') !== ''"
                :aria-describedby="describedBy('phone', true)"
            />
          </FormField>
        </div>
      </fieldset>

      <fieldset>
        <legend>{{ t('form.sections.address') }}</legend>

        <div class="fields-grid">
          <FormField
              id="field-street"
              class="full-width"
              :label="t('form.fields.street')"
              required
              :error="errorFor('street')"
          >
            <input
                id="field-street"
                v-model="form.street"
                type="text"
                autocomplete="street-address"
                required
                :aria-invalid="errorFor('street') !== ''"
                :aria-describedby="describedBy('street')"
            />
          </FormField>

          <FormField
              id="field-city"
              class="full-width"
              :label="t('form.fields.city')"
              required
              :error="errorFor('city')"
          >
            <input
                id="field-city"
                v-model="form.city"
                type="text"
                autocomplete="address-level2"
                required
                :aria-invalid="errorFor('city') !== ''"
                :aria-describedby="describedBy('city')"
            />
          </FormField>

          <FormField
              id="field-province"
              :label="t('form.fields.province')"
              required
              :error="errorFor('province')"
          >
            <select
                id="field-province"
                v-model="form.province"
                autocomplete="address-level1"
                required
                :aria-invalid="errorFor('province') !== ''"
                :aria-describedby="describedBy('province')"
            >
              <option value="">{{ t('form.choose') }}</option>

              <option
                  v-for="province in PROVINCES"
                  :key="province"
                  :value="province"
              >
                {{ province }}
              </option>
            </select>
          </FormField>

          <FormField
              id="field-postalCode"
              :label="t('form.fields.postalCode')"
              required
              :hint="t('form.hints.postalCode')"
              :error="errorFor('postalCode')"
          >
            <input
                id="field-postalCode"
                v-model="form.postalCode"
                type="text"
                autocomplete="postal-code"
                required
                :aria-invalid="errorFor('postalCode') !== ''"
                :aria-describedby="describedBy('postalCode', true)"
            />
          </FormField>
        </div>
      </fieldset>

      <fieldset>
        <legend>{{ t('form.sections.project') }}</legend>

        <div class="fields-grid">
          <FormField
              id="field-projectType"
              :label="t('form.fields.projectType')"
              required
              :error="errorFor('projectType')"
          >
            <select
                id="field-projectType"
                v-model="form.projectType"
                required
                :aria-invalid="errorFor('projectType') !== ''"
                :aria-describedby="describedBy('projectType')"
            >
              <option value="">{{ t('form.choose') }}</option>

              <option
                  v-for="type in PROJECT_TYPES"
                  :key="type"
                  :value="type"
              >
                {{ t(`form.projectTypes.${type}`) }}
              </option>
            </select>
          </FormField>

          <FormField
              id="field-requestedWindowCount"
              :label="t('form.fields.requestedWindowCount')"
              required
              :error="errorFor('requestedWindowCount')"
          >
            <input
                id="field-requestedWindowCount"
                v-model="form.requestedWindowCount"
                type="text"
                inputmode="numeric"
                required
                :aria-invalid="errorFor('requestedWindowCount') !== ''"
                :aria-describedby="describedBy('requestedWindowCount')"
            />
          </FormField>
        </div>
      </fieldset>

      <fieldset>
        <legend>{{ t('form.sections.optional') }}</legend>

        <div class="fields-grid">
          <FormField
              id="field-mainObjective"
              :label="t('form.fields.mainObjective')"
              :error="errorFor('mainObjective')"
          >
            <select
                id="field-mainObjective"
                v-model="form.mainObjective"
                :aria-invalid="errorFor('mainObjective') !== ''"
                :aria-describedby="describedBy('mainObjective')"
            >
              <option value="">{{ t('form.choose') }}</option>

              <option
                  v-for="objective in OBJECTIVES"
                  :key="objective"
                  :value="objective"
              >
                {{ t(`form.objectives.${objective}`) }}
              </option>
            </select>
          </FormField>

          <FormField
              id="field-privacyImportance"
              :label="t('form.fields.privacyImportance')"
              :error="errorFor('privacyImportance')"
          >
            <select
                id="field-privacyImportance"
                v-model="form.privacyImportance"
                :aria-invalid="errorFor('privacyImportance') !== ''"
                :aria-describedby="describedBy('privacyImportance')"
            >
              <option value="">{{ t('form.choose') }}</option>

              <option
                  v-for="level in IMPORTANCE_LEVELS"
                  :key="level"
                  :value="level"
              >
                {{ level }}
              </option>
            </select>
          </FormField>

          <FormField
              id="field-desiredFilm"
              class="full-width"
              :label="t('form.fields.desiredFilm')"
              :hint="t('form.hints.desiredFilm')"
              :error="errorFor('desiredFilm')"
          >
            <input
                id="field-desiredFilm"
                v-model="form.desiredFilm"
                type="text"
                :aria-invalid="errorFor('desiredFilm') !== ''"
                :aria-describedby="describedBy('desiredFilm', true)"
            />
          </FormField>

          <FormField
              id="field-projectDescription"
              class="full-width"
              :label="t('form.fields.projectDescription')"
              :error="errorFor('projectDescription')"
          >
            <textarea
                id="field-projectDescription"
                v-model="form.projectDescription"
                rows="5"
                :aria-invalid="errorFor('projectDescription') !== ''"
                :aria-describedby="describedBy('projectDescription')"
            ></textarea>
          </FormField>
        </div>
      </fieldset>

      <div class="form-actions">
        <p
            v-if="generalError"
            class="general-error"
            role="alert"
            data-test="general-error"
        >
          {{ t(generalError) }}
        </p>

        <button
            type="submit"
            class="submit"
            :disabled="submitting"
            data-test="submit"
        >
          {{ submitting ? t('form.submitting') : t('form.submit') }}
        </button>
      </div>
    </form>
  </main>
</template>

<style scoped>
.quote-request {
  width: 100%;
  max-width: 800px;
  margin-inline: auto;
}

.form-heading {
  margin-bottom: 32px;
}

/* US-63: back to the home page, 44 px high so it is easy to tap */
.back-home {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  margin-bottom: 16px;
  color: var(--color-text);
  font-weight: 600;
  text-decoration: none;
}

.back-home:hover {
  color: var(--color-primary-hover);
  text-decoration: underline;
}

.heading-accent,
.confirmation-accent {
  width: 48px;
  height: 4px;
  margin-bottom: 20px;
  border-radius: 999px;
}

.heading-accent {
  background: var(--color-gold);
}

.form-intro {
  max-width: 640px;
  margin-top: 16px;
  color: var(--color-text-muted);
}

fieldset {
  min-width: 0;
  margin: 0 0 28px;
  padding: 20px 24px 24px;

  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);

  background: var(--color-surface);
}

legend {
  max-width: 100%;
  padding: 0 8px;

  color: var(--color-heading);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.25;
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}

.fields-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;
}

.full-width {
  grid-column: 1 / -1;
}

.general-error {
  margin-bottom: 28px;
  padding: 16px 20px;

  border: 1px solid var(--color-error);
  border-radius: var(--radius-control);

  background: var(--color-error-background);
  color: var(--color-error);

  font-size: 14px;
  line-height: 1.5;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  padding-top: 4px;
}

.submit {
  min-width: 220px;
}

.confirmation {
  padding: clamp(24px, 5vw, 48px);

  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);

  background: var(--color-surface);
}

.confirmation-accent {
  background: var(--color-success);
}

.confirmation-message {
  margin-top: 20px;
  color: var(--color-text-muted);
}

.confirmation-reference {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px 12px;

  margin: 24px 0;
  padding: 16px;

  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);

  background: var(--color-background);
}

.confirmation-reference span {
  color: var(--color-text-muted);
  font-size: 14px;
}

.confirmation-reference strong {
  min-width: 0;
  color: var(--color-heading);
  overflow-wrap: anywhere;
}

@media (max-width: 600px) {
  fieldset {
    margin-bottom: 24px;
    padding: 16px 16px 20px;
  }

  legend {
    font-size: 18px;
  }

  .fields-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
  }

  .form-actions,
  .submit {
    width: 100%;
  }

  .confirmation button {
    width: 100%;
  }
}
</style>
