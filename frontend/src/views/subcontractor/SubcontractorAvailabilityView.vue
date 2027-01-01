<script setup lang="ts">
import { inject, nextTick, onMounted, reactive, ref, useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import AvailabilityList from '@/components/AvailabilityList.vue'
import FormField from '@/components/FormField.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import {
  addAvailability,
  listMyAvailabilities,
  removeAvailability,
} from '@/services/subcontractorAvailabilityService'
import type {
  AvailabilityDraft,
  AvailabilityField,
  AvailabilityFieldErrors,
  SubcontractorAvailability,
} from '@/types/subcontractorAvailability'
import { validateAvailability } from '@/utils/validateAvailability'

const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const form = useTemplateRef<HTMLFormElement>('form')

const fields = [
  { name: 'date', type: 'date' },
  { name: 'startTime', type: 'time' },
  { name: 'endTime', type: 'time' },
] as const

function emptyDraft(): AvailabilityDraft {
  return { date: '', startTime: '', endTime: '' }
}

const availabilities = ref<SubcontractorAvailability[]>([])
const timeZone = ref<string>()
const draft = reactive<AvailabilityDraft>(emptyDraft())
const fieldCodes = ref<AvailabilityFieldErrors>({})
const serverMessages = ref<AvailabilityFieldErrors>({})
const loading = ref(true)
const loadError = ref<string | null>(null)
const saving = ref(false)
const saveError = ref<string | null>(null)
const removing = ref<number | null>(null)
const removeError = ref(false)

function requestErrorKey(error: unknown, fallback: string) {
  if (error instanceof ApiError && error.kind === 'permission') return 'availability.errors.permission'
  if (error instanceof ApiError && error.kind === 'network') return 'availability.errors.network'
  return fallback
}

function fieldError(field: AvailabilityField) {
  const code = fieldCodes.value[field]
  return code ? t(code) : serverMessages.value[field]
}

function byStart(first: SubcontractorAvailability, second: SubcontractorAvailability) {
  return first.startsAt.localeCompare(second.startsAt) || first.id - second.id
}

async function load() {
  loading.value = true
  loadError.value = null
  try {
    await session?.ensureLinked?.()
    const token = await requireAccountToken(session)
    const saved = await listMyAvailabilities(token, locale.value)
    availabilities.value = saved.availabilities
    timeZone.value = saved.timeZone
  } catch (error) {
    loadError.value = requestErrorKey(error, 'availability.errors.load')
  } finally {
    loading.value = false
  }
}

async function focusFirstError() {
  await nextTick()
  const first = fields.find(({ name }) => fieldError(name))
  const input = first && form.value?.elements.namedItem(first.name)
  if (input instanceof HTMLElement) input.focus()
}

function showServerErrors(error: unknown) {
  if (!(error instanceof ApiError) || error.kind !== 'validation') return false
  for (const problem of error.fieldErrors) {
    const field = fields.find(({ name }) => name === problem.field)
    if (field) serverMessages.value[field.name] = problem.message
  }
  return Object.keys(serverMessages.value).length > 0
}

async function submit() {
  if (saving.value) return
  saveError.value = null
  serverMessages.value = {}
  fieldCodes.value = validateAvailability(draft, new Date(), timeZone.value)
  if (Object.keys(fieldCodes.value).length) {
    await focusFirstError()
    return
  }

  saving.value = true
  try {
    const token = await requireAccountToken(session)
    const saved = await addAvailability({ ...draft }, token, locale.value)
    availabilities.value = [...availabilities.value, saved].sort(byStart)
    Object.assign(draft, emptyDraft())
  } catch (error) {
    if (!showServerErrors(error)) saveError.value = requestErrorKey(error, 'availability.errors.save')
  } finally {
    saving.value = false
  }
  await focusFirstError()
}

async function remove(availability: SubcontractorAvailability) {
  if (removing.value !== null) return
  removing.value = availability.id
  removeError.value = false
  try {
    const token = await requireAccountToken(session)
    await removeAvailability(availability.id, token, locale.value)
    availabilities.value = availabilities.value.filter((item) => item.id !== availability.id)
  } catch {
    removeError.value = true
  } finally {
    removing.value = null
  }
}

onMounted(load)
</script>

<template>
  <div class="owner-main availability-page">
    <div class="owner-page-heading">
      <p>{{ t('subcontractorWork.workspace') }}</p>
      <h1>{{ t('availability.title') }}</h1>
    </div>

    <p class="availability-intro">{{ t('availability.intro') }}</p>

    <section class="owner-card availability-section" aria-labelledby="availability-add-title">
      <h2 id="availability-add-title">{{ t('availability.addTitle') }}</h2>
      <form ref="form" class="availability-form" novalidate @submit.prevent="submit">
        <div class="availability-fields">
          <FormField
            v-for="field in fields"
            :id="`availability-${field.name}`"
            :key="field.name"
            :label="t(`availability.${field.name}Label`)"
            :error="fieldError(field.name)"
            required
          >
            <input
              :id="`availability-${field.name}`"
              v-model="draft[field.name]"
              :name="field.name"
              :type="field.type"
              :aria-invalid="fieldError(field.name) ? true : undefined"
              :aria-describedby="fieldError(field.name) ? `availability-${field.name}-error` : undefined"
              :disabled="saving"
              required
            />
          </FormField>
        </div>
        <p v-if="saveError" class="owner-request-error" role="alert" data-test="availability-save-error">
          {{ t(saveError) }}
        </p>
        <button type="submit" class="owner-button availability-submit" :disabled="saving" :aria-busy="saving">
          {{ t(saving ? 'availability.adding' : 'availability.add') }}
        </button>
      </form>
    </section>

    <section class="availability-section" aria-labelledby="availability-list-title">
      <h2 id="availability-list-title">{{ t('availability.listTitle') }}</h2>

      <StatusNotice v-if="loading" :title="t('availability.loading')" />
      <StatusNotice v-else-if="loadError" tone="error" :title="t(loadError)" data-test="availability-load-error">
        <button type="button" @click="load">{{ t('availability.retry') }}</button>
      </StatusNotice>
      <StatusNotice
        v-else-if="availabilities.length === 0"
        :title="t('availability.empty')"
        data-test="availability-empty"
      />
      <template v-else>
        <p v-if="removeError" class="owner-request-error" role="alert" data-test="availability-remove-error">
          {{ t('availability.errors.remove') }}
        </p>
        <AvailabilityList :availabilities="availabilities" :time-zone="timeZone">
          <template #actions="{ availability, day, hours }">
            <button
              type="button"
              class="owner-button owner-button--secondary"
              :aria-label="t('availability.removeSlot', { day, hours })"
              :aria-busy="removing === availability.id"
              :disabled="removing !== null"
              data-test="availability-remove"
              @click="remove(availability)"
            >
              {{ t('availability.remove') }}
            </button>
          </template>
        </AvailabilityList>
      </template>
    </section>
  </div>
</template>

<style scoped>
.availability-page,
.availability-section,
.availability-form {
  display: grid;
  gap: var(--space-16);
}

.availability-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.availability-intro {
  color: var(--color-text-muted);
}

.availability-fields {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-12);
}

.availability-submit {
  justify-self: start;
}

@media (max-width: 700px) {
  .availability-fields {
    grid-template-columns: 1fr;
  }

  .availability-submit {
    justify-self: stretch;
  }
}
</style>
