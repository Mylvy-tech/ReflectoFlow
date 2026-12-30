<script setup lang="ts">
import { computed, inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import FormPage from '@/components/FormPage.vue'
import AppointmentConfirmation from '@/components/AppointmentConfirmation.vue'
import { installationDuration, installationWindow } from '@/utils/formatInstallationTime'
import { ApiError, requireAccountToken } from '@/services/api'
import {
  loadCalendar, scheduleInstallation, type InstallationCalendar, type InstallationSlot,
} from '@/services/appointmentService'

const props = defineProps<{ quoteId: number, fromAppointments?: boolean }>()
const session = inject(accountSessionKey, null)
const router = useRouter()
const { t, locale } = useI18n()
const calendar = ref<InstallationCalendar>()
const date = ref('')
const selected = ref('')
const month = ref(new Date())
const loading = ref(false)
const saving = ref(false)
const warning = ref<'' | 'error' | 'conflict' | 'alreadyBooked' | 'unknown' | 'denied'>('')
let revision = 0

// Calendar cells represent business dates. Only appointment instants need a time zone conversion.
const iso = (day: Date) => day.toISOString().slice(0, 10)
const label = (day: Date, options: Intl.DateTimeFormatOptions) =>
  day.toLocaleDateString(locale.value, { ...options, timeZone: 'UTC' })
// January 7, 2024 was a Sunday, matching getUTCDay() index 0.
const weekdays = computed(() => Array.from({ length: 7 }, (_, i) =>
  label(new Date(Date.UTC(2024, 0, 7 + i)), { weekday: 'short' })))
const days = computed(() => {
  const year = month.value.getUTCFullYear()
  const index = month.value.getUTCMonth()
  const count = new Date(Date.UTC(year, index + 1, 0)).getUTCDate()
  return Array.from({ length: count }, (_, i) => new Date(Date.UTC(year, index, i + 1)))
})

function times(slot: InstallationSlot) {
  return installationWindow(slot.startsAt, slot.endsAt, locale.value, calendar.value?.timeZone)
}

function moveMonth(delta: number) {
  revision++
  month.value = new Date(Date.UTC(month.value.getUTCFullYear(), month.value.getUTCMonth() + delta, 1))
  date.value = selected.value = warning.value = ''
  loading.value = false
}

async function load(day = '', conflict = false) {
  const current = ++revision
  const id = props.quoteId
  date.value = day
  selected.value = ''
  warning.value = conflict ? 'conflict' : ''
  loading.value = true
  try {
    const token = await requireAccountToken(session)
    const result = await loadCalendar(id, day, token, locale.value)
    if (current !== revision) return
    calendar.value = result
    if (!day) month.value = new Date(result.today.slice(0, 7) + '-01T00:00:00Z')
    if (result.booked && conflict) warning.value = 'alreadyBooked'
  } catch (error) {
    if (current !== revision) return
    warning.value = error instanceof ApiError && error.kind === 'permission' ? 'denied' : 'error'
    calendar.value = undefined
  } finally {
    if (current === revision) loading.value = false
  }
}

watch(() => props.quoteId, () => {
  calendar.value = undefined
  saving.value = false
  void load()
}, { immediate: true })

async function confirm() {
  if (!calendar.value?.canSchedule || !selected.value || saving.value) return
  const current = revision
  const id = props.quoteId
  const start = selected.value
  saving.value = true
  warning.value = ''
  try {
    const token = await requireAccountToken(session)
    const booking = await scheduleInstallation(id, start, token, locale.value)
    if (current === revision) calendar.value = { ...calendar.value, canSchedule: false, slots: [], booked: booking }
  } catch (error) {
    if (current !== revision) return
    if (error instanceof ApiError && error.code === 'appointment.unavailable') {
      await load(date.value, true)
    } else {
      calendar.value = undefined
      warning.value = error instanceof ApiError && error.kind === 'permission' ? 'denied' : 'unknown'
    }
  } finally {
    if (id === props.quoteId) saving.value = false
  }
}

const returnToDashboard = computed(() => props.fromAppointments || !!calendar.value?.booked)
const leaveLabel = computed(() => {
  if (calendar.value?.canSchedule) return t('installation.cancel')
  return t(returnToDashboard.value ? 'myAppointments.title' : 'installation.back')
})

function leave() {
  if (returnToDashboard.value) {
    void router.replace({ name: 'client-dashboard' })
  } else {
    void router.replace({ name: 'client-quote', params: { quoteId: props.quoteId } })
  }
}
</script>

<template>
  <FormPage>
    <template #heading>
      <h1>{{ t(calendar?.booked ? 'installation.scheduled' : 'installation.title') }}</h1>
    </template>
    <AppointmentConfirmation
      v-if="calendar?.booked"
      :booking="calendar.booked"
      :quote-id="quoteId"
      :time-zone="calendar.timeZone"
    />
    <template v-else-if="calendar?.canSchedule">
      <h2>{{ t('installation.choose') }}</h2>
      <p v-if="calendar.labourHours" class="duration">
        {{ t('installation.estimate', { duration: installationDuration(calendar.labourHours, locale) }) }}
      </p>
      <div class="month">
        <button :aria-label="t('installation.previous')" :disabled="saving || iso(month).slice(0, 7) <= calendar.today.slice(0, 7)" @click="moveMonth(-1)">‹</button>
        <strong aria-live="polite">{{ label(month, { month: 'long', year: 'numeric' }) }}</strong>
        <button :aria-label="t('installation.next')" :disabled="saving" @click="moveMonth(1)">›</button>
      </div>
      <div class="days">
        <span v-for="day in weekdays" :key="day">{{ day }}</span>
        <button
          v-for="day in days" :key="iso(day)" :data-date="iso(day)"
          :style="{ gridColumn: day.getUTCDay() + 1 }"
          :aria-label="label(day, { dateStyle: 'full' })" :aria-pressed="date === iso(day)"
          :aria-current="iso(day) === calendar.today ? 'date' : undefined"
          :disabled="saving || iso(day) < calendar.today" @click="load(iso(day))"
        >{{ day.getUTCDate() }}</button>
      </div>
    </template>
    <p v-else-if="calendar?.labourHours" role="status">
      {{ t('installation.longVisit', { duration: installationDuration(calendar.labourHours, locale) }) }}
    </p>
    <p v-else-if="calendar" role="status">{{ t('installation.unavailable') }}</p>
    <p v-if="warning" role="alert">{{ t('installation.' + warning) }}</p>
    <p v-if="loading" role="status">{{ t('installation.loading') }}</p>
    <section v-else-if="calendar?.canSchedule && date" aria-live="polite">
      <h2>{{ t('installation.times', { date: label(new Date(date), { dateStyle: 'long' }) }) }}</h2>
      <p v-if="!calendar.slots.length">{{ t('installation.none') }}</p>
      <div class="slots">
        <button
          v-for="slot in calendar.slots" :key="slot.startsAt" :disabled="saving"
          :aria-pressed="selected === slot.startsAt" @click="selected = slot.startsAt; warning = ''"
        >{{ times(slot) }}</button>
      </div>
    </section>
    <div class="actions">
      <button :disabled="saving" data-test="leave" @click="leave">
        {{ leaveLabel }}
      </button>
      <button
        v-if="calendar?.canSchedule" class="primary" data-test="confirm"
        :disabled="saving || !selected" @click="confirm"
      >{{ t(saving ? 'installation.saving' : 'installation.confirm') }}</button>
      <button v-else-if="warning === 'error' || warning === 'unknown'" class="primary" @click="load()">
        {{ t(warning === 'unknown' ? 'installation.check' : 'installation.retry') }}
      </button>
    </div>
  </FormPage>
</template>

<style scoped>
h2 { font-size: var(--font-size-h3); }
.duration { color: var(--color-text-muted); margin: 4px 0 20px; }
.month, .actions { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.month { background: var(--color-cream); border-radius: var(--radius-control); }
.month button { width: 44px; font-size: 1.6rem; }
.days, .slots { display: grid; gap: 4px; }
.days { grid-template-columns: repeat(7, 1fr); text-align: center; }
.days span { color: var(--color-text-muted); font-size: var(--font-size-small); padding: 12px 0 4px; }
section:not(.confirmation), [role=alert], [role=status] { margin-top: 20px; }
.slots { grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 10px; margin-top: 12px; }
.actions { margin-top: 24px; padding-top: 20px; border-top: 1px solid var(--color-border); flex-wrap: wrap; }
button {
  min-height: 44px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  color: var(--color-heading);
  background: var(--color-surface);
  font: inherit;
  cursor: pointer;
}
.slots button, .actions button { padding: 10px 16px; border-color: var(--color-border); font-weight: 700; }
button[aria-current=date] { border-color: var(--color-gold); }
button:enabled:hover { border-color: var(--color-navy); }
button:focus-visible { outline: 2px solid var(--color-focus); outline-offset: 1px; }
button[aria-pressed=true] { background: var(--color-navy); color: var(--color-white); }
.actions .primary { background: var(--color-gold); border-color: var(--color-gold); }
button:disabled { opacity: .45; cursor: default; }
[role=alert] {
  padding: 16px;
  border-radius: var(--radius-control);
  color: var(--color-error);
  background: var(--color-error-background);
}
</style>
