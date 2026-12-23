<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import FormField from './FormField.vue'

const props = defineProps<{
  id: string
  label: string
  min: string
  hint?: string
  error?: string
  disabled?: boolean
}>()
const value = defineModel<string>({ required: true })
const { t, locale } = useI18n()
const language = computed(() => locale.value === 'fr' ? 'fr-CA' : 'en-CA')
const open = ref(false)
const activeDate = ref('')
const trigger = ref<HTMLButtonElement>()
const grid = ref<HTMLTableElement>()

function date(value: string) { return new Date(`${value}T00:00:00Z`) }
function dateKey(day: Date) { return day.toISOString().split('T')[0]! }
function moveDays(value: string, count: number) {
  const day = date(value)
  day.setUTCDate(day.getUTCDate() + count)
  return dateKey(day)
}

const longDate = computed(() => new Intl.DateTimeFormat(language.value, { dateStyle: 'long', timeZone: 'UTC' }))
const monthHeading = computed(() => new Intl.DateTimeFormat(language.value, {
  month: 'long', year: 'numeric', timeZone: 'UTC',
}).format(date(activeDate.value)))
const months = computed(() => {
  const format = new Intl.DateTimeFormat(language.value, { month: 'short', timeZone: 'UTC' })
  return Array.from({ length: 12 }, (_, month) => format.format(new Date(Date.UTC(2027, month, 1))))
})
const weekdays = computed(() => {
  const format = new Intl.DateTimeFormat(language.value, { weekday: 'short', timeZone: 'UTC' })
  return Array.from({ length: 7 }, (_, day) => format.format(new Date(Date.UTC(2027, 0, 3 + day))))
})
const month = computed(() => activeDate.value.slice(0, 7))
const weeks = computed(() => {
  const first = `${month.value}-01`
  const monthEnd = date(first)
  monthEnd.setUTCMonth(monthEnd.getUTCMonth() + 1, 0)
  const offset = date(first).getUTCDay()
  return Array.from({ length: Math.ceil((offset + monthEnd.getUTCDate()) / 7) }, (_, week) =>
    Array.from({ length: 7 }, (_, day) => moveDays(first, week * 7 + day - offset)),
  )
})

async function focusDay() {
  await nextTick()
  grid.value?.querySelector<HTMLButtonElement>('button[tabindex="0"]')?.focus()
}

function toggle() {
  open.value = !open.value
  if (!open.value) return
  activeDate.value = value.value >= props.min ? value.value : props.min
  void focusDay()
}

function close() {
  open.value = false
  trigger.value?.focus()
}

function choose(day: string) {
  value.value = day
  close()
}

function dismiss(event: KeyboardEvent) {
  if (!open.value) return
  event.stopPropagation()
  event.preventDefault()
  close()
}

function changeMonth(year: number, nextMonth: number) {
  const day = date(`${month.value}-01`)
  day.setUTCFullYear(year, nextMonth, 1)
  if (day.getUTCFullYear() > 9999 || day.getUTCFullYear() < 1) return
  const first = dateKey(day)
  const end = new Date(day)
  end.setUTCMonth(end.getUTCMonth() + 1, 0)
  const dayOfMonth = Math.min(date(activeDate.value).getUTCDate(), end.getUTCDate())
  const next = moveDays(first, dayOfMonth - 1)
  activeDate.value = next < props.min ? props.min : next
}

function navigateMonth(offset: number) {
  if (offset < 0 && month.value <= props.min.slice(0, 7)) return
  const current = date(activeDate.value)
  changeMonth(current.getUTCFullYear(), current.getUTCMonth() + offset)
}

function updateYear(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.validity.valid && input.value) changeMonth(input.valueAsNumber, date(activeDate.value).getUTCMonth())
  input.value = month.value.slice(0, 4)
}

function moveFocus(event: KeyboardEvent) {
  const weekday = date(activeDate.value).getUTCDay()
  const offset = new Map([
    ['ArrowLeft', -1], ['ArrowRight', 1], ['ArrowUp', -7], ['ArrowDown', 7], ['Home', -weekday], ['End', 6 - weekday],
  ]).get(event.key)
  if (event.key === 'PageUp' || event.key === 'PageDown') {
    navigateMonth(event.key === 'PageUp' ? -1 : 1)
  } else if (offset !== undefined) {
    const day = moveDays(activeDate.value, offset)
    if (day >= props.min && !day.startsWith('+')) activeDate.value = day
  } else return
  event.preventDefault()
  void focusDay()
}
</script>

<template>
  <div class="date-picker" @keydown.esc="dismiss">
    <FormField :id="id" :label="label" :hint="error ? undefined : hint" :error="error" required>
      <button
        :id="id"
        ref="trigger"
        type="button"
        class="date-trigger"
        :aria-label="`${label}: ${value ? longDate.format(date(value)) : t('datePicker.choose')}`"
        :aria-expanded="open"
        :aria-controls="open ? `${id}-calendar` : undefined"
        :aria-invalid="error ? true : undefined"
        :aria-describedby="error ? `${id}-error` : hint ? `${id}-hint` : undefined"
        :disabled="disabled"
        @click="toggle"
      >{{ value ? longDate.format(date(value)) : t('datePicker.choose') }}</button>
    </FormField>

    <div v-if="open" :id="`${id}-calendar`" class="calendar">
      <div class="calendar-nav">
        <button type="button" :aria-label="t('datePicker.previousMonth')" :aria-disabled="month <= min.slice(0, 7)" @click="navigateMonth(-1)">‹</button>
        <select :aria-label="t('datePicker.month')" :value="date(activeDate).getUTCMonth()" @change="changeMonth(date(activeDate).getUTCFullYear(), Number(($event.target as HTMLSelectElement).value))">
          <option v-for="(name, index) in months" :key="name" :value="index" :disabled="month.slice(0, 4) === min.slice(0, 4) && index + 1 < Number(min.slice(5, 7))">{{ name }}</option>
        </select>
        <input type="number" inputmode="numeric" :aria-label="t('datePicker.year')" :min="Number(min.slice(0, 4))" max="9999" :value="month.slice(0, 4)" @change="updateYear" @keydown.enter.prevent="updateYear" />
        <button type="button" :aria-label="t('datePicker.nextMonth')" :aria-disabled="month === '9999-12'" @click="navigateMonth(1)">›</button>
      </div>
      <p class="sr-only" role="status">{{ monthHeading }}</p>
      <table ref="grid" role="grid" :aria-label="monthHeading">
        <thead>
          <tr><th v-for="day in weekdays" :key="day" scope="col">{{ day }}</th></tr>
        </thead>
        <tbody>
          <tr v-for="week in weeks" :key="week[0]">
            <td v-for="day in week" :key="day" :aria-selected="day === value">
              <button
                v-if="day.startsWith(month) || day > `${month}-31`"
                type="button"
                :data-date="day"
                :aria-label="longDate.format(date(day))"
                :aria-current="day === min ? 'date' : undefined"
                :tabindex="day === activeDate ? 0 : -1"
                :disabled="day < min || !day.startsWith(month)"
                @keydown="moveFocus"
                @click="choose(day)"
              >{{ Number(day.slice(8)) }}</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.date-trigger {
  min-height: 51px;
  width: 100%;
  padding: var(--space-12);
  justify-content: flex-start;
  text-align: start;
  font-weight: 400;
  border: 1px solid var(--color-border-hover);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-heading);
}

.date-trigger[aria-invalid='true'] { border-color: var(--color-error); }
.date-trigger:hover:not(:disabled) { background: var(--color-surface); color: var(--color-heading); }
.date-trigger[aria-expanded='true'] { box-shadow: inset 0 0 0 1px var(--color-focus); }
.date-trigger:disabled { cursor: default; }

.calendar {
  width: 369px;
  margin-top: var(--space-12);
  padding: var(--space-12);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.calendar-nav {
  display: grid;
  grid-template-columns: 40px minmax(0, 1fr) minmax(0, 1fr) 40px;
  align-items: center;
  gap: var(--space-8);
  margin-bottom: var(--space-12);
}

.calendar-nav :is(select, input) {
  min-width: 0;
  width: 100%;
  min-height: 40px;
  padding: 4px;
  background: var(--color-surface);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

table { width: 100%; table-layout: fixed; border-spacing: 0; }
th { font-size: var(--font-size-small); color: var(--color-text-muted); font-weight: 400; }
td { padding: 2px; text-align: center; }
.calendar button {
  width: 100%;
  min-height: 40px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-heading);
  font-weight: 400;
}

.calendar-nav button { font-size: 1.5rem; }
.calendar :is(button:disabled, button[aria-disabled='true']) { color: var(--color-text-muted); opacity: 0.65; cursor: default; }
.calendar button:not(:disabled, [aria-disabled='true']):hover { background: var(--color-background-soft); }
.calendar td[aria-selected='true'] button {
  background: var(--color-brand);
  color: var(--color-white);
  box-shadow: inset 0 0 0 2px var(--color-focus);
}

@media (max-width: 600px) {
  .calendar { width: min(369px, 100%); }
}
</style>
