<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { InstallationBooking } from '@/services/appointmentService'

const props = defineProps<{ booking: InstallationBooking, quoteId: number, timeZone: string }>()
const { t, locale } = useI18n()

const details = computed(() => {
  const start = new Date(props.booking.startsAt)
  const end = new Date(props.booking.endsAt)
  const time = new Intl.DateTimeFormat(locale.value, { timeStyle: 'short', timeZone: props.timeZone })
  const hours = (end.getTime() - start.getTime()) / 3600000
  return {
    date: start.toLocaleDateString(locale.value, { dateStyle: 'full', timeZone: props.timeZone }),
    window: time.format(start) + ' – ' + time.format(end),
    duration: new Intl.NumberFormat(locale.value, {
      style: 'unit', unit: 'hour', unitDisplay: 'long',
    }).format(hours),
  }
})
</script>

<template>
  <section class="confirmation" aria-labelledby="installation-service">
    <header>
      <h2 id="installation-service">{{ t('myAppointments.service') }}</h2>
      <span v-if="booking.appointmentId" class="reference">
        {{ t('confirmationDetails.number', { id: booking.appointmentId }) }}
      </span>
    </header>
    <div class="summary" role="status">
      <svg viewBox="0 0 24 24" width="28" height="28" aria-hidden="true">
        <circle cx="12" cy="12" r="10" />
        <path d="m7.5 12 3 3 6-6" />
      </svg>
      <div>
        <time :datetime="booking.startsAt">{{ details.date }}</time>
        <p>{{ details.window }}</p>
      </div>
    </div>
    <dl>
      <div v-if="booking.serviceAddress">
        <dt>{{ t('confirmationDetails.address') }}</dt>
        <dd>
          {{ booking.serviceAddress.street }}<br />
          {{ booking.serviceAddress.city }}, {{ booking.serviceAddress.province }}
          {{ booking.serviceAddress.postalCode }}
        </dd>
      </div>
      <div>
        <dt>{{ t('confirmationDetails.duration') }}</dt>
        <dd>{{ details.duration }}</dd>
      </div>
      <div>
        <dt>{{ t('confirmationDetails.quote') }}</dt>
        <dd>
          <RouterLink :to="{ name: 'client-quote', params: { quoteId } }">
            {{ t('confirmationDetails.viewQuote', { id: quoteId }) }}
          </RouterLink>
        </dd>
      </div>
    </dl>
  </section>
</template>

<style scoped>
header, .summary { display: flex; align-items: center; gap: 12px; }
header { justify-content: space-between; flex-wrap: wrap; }
h2 { font-size: var(--font-size-h3); }
.reference { color: var(--color-text-muted); font-size: var(--font-size-small); }
.summary {
  margin: 20px 0;
  padding: 18px;
  border-radius: var(--radius-control);
  color: var(--color-success);
  background: var(--color-success-background);
}
svg { flex-shrink: 0; stroke: currentColor; fill: none; stroke-width: 1.8; stroke-linecap: round; }
time { display: block; font-size: 1.1rem; font-weight: 700; }
dl { margin: 0; }
dl div { display: grid; grid-template-columns: 36% 1fr; gap: 12px; padding: 14px 0; }
dl div + div { border-top: 1px solid var(--color-border); }
dl div:last-child { padding-bottom: 0; }
dt { color: var(--color-text-muted); }
dd { margin: 0; overflow-wrap: anywhere; font-weight: 600; }
a { color: var(--color-navy); text-underline-offset: 4px; }
a:hover { color: var(--color-focus); }
@media (max-width: 520px) {
  dl div { grid-template-columns: 1fr; gap: 4px; }
  .summary { padding: 14px; }
}
</style>
