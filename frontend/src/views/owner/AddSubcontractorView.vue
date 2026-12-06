<script setup lang="ts">
import { inject, nextTick, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import FormField from '@/components/FormField.vue'
import SubcontractorResult from '@/components/SubcontractorResult.vue'
import { ApiError } from '@/services/api'
import { createSubcontractor } from '@/services/subcontractorService'
import type {
  SavedSubcontractor,
  SubcontractorContact,
  SubcontractorField,
  SubcontractorFieldErrors,
} from '@/types/subcontractor'
import { normalizeSubcontractor, validateSubcontractor } from '@/utils/validateSubcontractor'

const session = inject(accountSessionKey, null)
const { t, te, locale } = useI18n()
const form = ref<HTMLFormElement | null>(null)
const heading = ref<HTMLHeadingElement | null>(null)
const contact = reactive<SubcontractorContact>({ fullName: '', email: '', phone: '' })
const errors = ref<SubcontractorFieldErrors>({})
const saving = ref(false)
const saved = ref<SavedSubcontractor | null>(null)
const requestError = ref<string | null>(null)
const fields = [
  { name: 'fullName', type: 'text', autocomplete: 'name' },
  { name: 'email', type: 'email', autocomplete: 'email' },
  { name: 'phone', type: 'tel', autocomplete: 'tel' },
] as const

onMounted(() => heading.value?.focus({ preventScroll: true }))

function fieldHint(field: SubcontractorField) {
  return field === 'fullName' || errors.value[field] ? undefined : t('owner.add.' + field + 'Hint')
}

function fieldError(field: SubcontractorField) {
  const code = errors.value[field]
  return code ? t(code) : undefined
}

function fieldDescription(field: SubcontractorField) {
  if (errors.value[field]) return field + '-error'
  if (fieldHint(field)) return field + '-hint'
}

async function focusFirstError() {
  await nextTick()
  const first = fields.find(({ name }) => errors.value[name])
  const input = first && form.value?.elements.namedItem(first.name)
  if (input instanceof HTMLElement) input.focus()
}

async function submit() {
  if (saving.value) return
  requestError.value = null
  const details = normalizeSubcontractor(contact)
  errors.value = validateSubcontractor(details)
  if (Object.keys(errors.value).length) {
    await focusFirstError()
    return
  }

  saving.value = true
  try {
    const token = await session?.getToken()
    if (!token) throw new ApiError('permission')
    saved.value = await createSubcontractor(details, token, locale.value)
  } catch (error) {
    showRequestError(error)
  } finally {
    saving.value = false
  }

  if (saved.value) {
    await nextTick()
    heading.value?.focus()
  } else {
    await focusFirstError()
  }
}

function showRequestError(error: unknown) {
  if (error instanceof ApiError && error.kind === 'validation') {
    for (const problem of error.fieldErrors) {
      const field = fields.find(({ name }) => name === problem.field)
      if (field && problem.code && te(problem.code)) errors.value[field.name] = problem.code
    }
    if (Object.keys(errors.value).length) return
  }

  if (error instanceof ApiError && error.kind === 'permission') {
    requestError.value = 'owner.add.permissionError'
  } else if (error instanceof ApiError && error.kind === 'network') {
    requestError.value = 'owner.add.networkError'
  } else {
    requestError.value = 'owner.add.saveError'
  }
}

async function addAnother() {
  saved.value = null
  Object.assign(contact, { fullName: '', email: '', phone: '' })
  await nextTick()
  heading.value?.focus()
}
</script>

<template>
  <main class="owner-main">
    <div class="page-heading">
      <p>{{ t('owner.workspace') }} / {{ t('owner.subcontractors') }}</p>
      <h1 ref="heading" tabindex="-1">{{ t(saved ? 'owner.add.added' : 'owner.add.title') }}</h1>
    </div>

    <SubcontractorResult v-if="saved" :record="saved" @add-another="addAnother" />
    <form v-else ref="form" class="subcontractor-flow" novalidate @submit.prevent="submit">
      <p class="instructions">{{ t('owner.add.intro') }}</p>
      <div class="owner-card contact-fields">
        <FormField
          v-for="field in fields"
          :id="field.name"
          :key="field.name"
          :label="t('owner.add.' + field.name)"
          :hint="fieldHint(field.name)"
          :error="fieldError(field.name)"
          :class="{ 'reserve-hint': field.name === 'fullName' && !errors.fullName }"
          required
        >
          <input
            :id="field.name"
            v-model="contact[field.name]"
            :name="field.name"
            :type="field.type"
            :autocomplete="field.autocomplete"
            :aria-invalid="errors[field.name] ? true : undefined"
            :aria-describedby="fieldDescription(field.name)"
            :disabled="saving"
            required
          />
        </FormField>
      </div>
      <p v-if="requestError" class="request-error" role="alert">{{ t(requestError) }}</p>
      <div class="form-actions">
        <button type="submit" class="owner-button" :disabled="saving" :aria-busy="saving">
          {{ t(saving ? 'owner.add.saving' : 'owner.add.submit') }}
        </button>
        <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-button owner-button--secondary">
          {{ t('owner.add.cancel') }}
        </RouterLink>
      </div>
    </form>
  </main>
</template>

<style scoped>
.page-heading {
  display: grid;
  gap: var(--space-8);
}

.page-heading p,
.instructions {
  color: var(--color-text-muted);
}

.page-heading p {
  font-size: 14px;
  line-height: 1.5;
}

.subcontractor-flow {
  display: grid;
  gap: var(--space-16);
  width: min(600px, 100%);
}

.contact-fields {
  display: grid;
  gap: var(--space-12);
}

.contact-fields input {
  min-height: 51px;
  color: var(--color-text-muted);
}

.reserve-hint {
  padding-bottom: 29px;
}

.contact-fields :deep(.required-marker) {
  margin-left: 0;
  color: inherit;
}

.form-actions {
  display: flex;
  gap: var(--space-8);
}

.request-error {
  color: var(--color-error);
}

.owner-button[aria-busy='true'] {
  background: var(--color-brand);
  box-shadow: none;
  color: var(--color-text-inverse);
}

@media (min-width: 701px) {
  .form-actions .owner-button {
    box-shadow: none;
  }
}

@media (max-width: 700px) {
  .contact-fields {
    padding: var(--space-16);
  }

  .form-actions {
    flex-direction: column;
  }
}
</style>
