<script setup lang="ts">
import { computed, inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import { requireAccountToken } from '@/services/api'
import { installationWindow } from '@/utils/formatInstallationTime'
import { getMyAppointments, type AppointmentDashboard } from '@/services/appointmentService'

const { locale, t } = useI18n()
const session = inject(accountSessionKey, null)
const dashboard = ref<AppointmentDashboard>()
const state = ref<'loading' | 'ready' | 'error'>('loading')
const sections = computed(() => {
  const data = dashboard.value
  if (!data) return []
  return (['upcoming', 'toSchedule', 'past'] as const)
    .map(key => ({ key, visits: data[key] }))
    .filter(section => section.visits.length > 0)
})

async function load() {
  state.value = 'loading'
  try {
    const token = await requireAccountToken(session)
    dashboard.value = await getMyAppointments(token, locale.value)
    state.value = 'ready'
  } catch {
    state.value = 'error'
  }
}

onMounted(load)

function format(instant: string, options: Intl.DateTimeFormatOptions) {
  return new Intl.DateTimeFormat(locale.value + '-CA', {
    ...options, timeZone: dashboard.value?.timeZone,
  }).format(new Date(instant))
}
</script>

<template>
  <main aria-labelledby="appointments-title">
    <h1 id="appointments-title">{{ t('myAppointments.title') }}</h1>
    <p v-if="state === 'loading'" role="status">{{ t('myAppointments.loading') }}</p>
    <div v-else-if="state === 'error'" class="notice">
      <p role="alert">{{ t('myAppointments.error') }}</p>
      <button class="button" @click="load">{{ t('installation.retry') }}</button>
    </div>
    <div v-else-if="!sections.length" class="notice" role="status">
      <svg viewBox="0 0 24 24" width="44" height="44" aria-hidden="true">
        <rect x="3" y="5" width="18" height="16" rx="3" />
        <path d="M3 10h18M8 3v4m8-4v4M8 15h2m4 0h2" />
      </svg>
      <h2>{{ t('myAppointments.empty') }}</h2>
      <p>{{ t('myAppointments.hint') }}</p>
    </div>
    <template v-else>
      <section v-for="{ key, visits } in sections" :key="key" :aria-labelledby="key" :class="key">
        <h2 :id="key">{{ t('myAppointments.' + key) }} <span>{{ visits.length }}</span></h2>
        <ul>
          <li v-for="visit in visits" :key="visit.quoteId">
            <div class="date" aria-hidden="true">
              <template v-if="visit.startsAt">
                {{ format(visit.startsAt, { month: 'short' }) }}
                <strong>{{ format(visit.startsAt, { day: 'numeric' }) }}</strong>
              </template>
              <svg v-else viewBox="0 0 24 24" width="30" height="30">
                <rect x="3" y="5" width="18" height="16" rx="3" />
                <path d="M3 10h18M8 3v4m8-4v4M12 13v5m-2.5-2.5h5" />
              </svg>
            </div>
            <div class="info">
              <h3>{{ t('myAppointments.service') }}</h3>
              <p v-if="visit.startsAt && visit.endsAt" class="time">
                <time :datetime="visit.startsAt">{{ format(visit.startsAt, { dateStyle: 'full' }) }}</time>
                <span>{{ installationWindow(visit.startsAt, visit.endsAt, locale + '-CA', dashboard?.timeZone) }}</span>
              </p>
              <p>{{ visit.street }}, {{ visit.city }}</p>
            </div>
            <RouterLink
              :class="visit.startsAt ? 'details' : 'button'"
              :to="{ name: 'client-schedule', params: { quoteId: visit.quoteId }, query: { from: 'appointments' } }"
            >
              {{ t(visit.startsAt ? 'myAppointments.details' : 'myAppointments.schedule') }}
              <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true"><path d="m6 3 5 5-5 5" /></svg>
            </RouterLink>
          </li>
        </ul>
      </section>
    </template>
  </main>
</template>

<style scoped>
main { min-height: 50vh; padding-block: 12px; }
h1 { margin-bottom: 10px; }
h2, h3 { font-size: 1.15rem; }
h2 { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
h2 span { background: var(--color-pale); font-size: .875rem; border-radius: 16px; padding: 4px 10px; }
p { color: var(--color-text-muted); }
section, .notice { margin-top: 32px; }
ul { display: grid; gap: 12px; list-style: none; padding: 0; }
li, .notice {
  display: grid;
  align-items: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
}
li { grid-template-columns: auto minmax(0, 1fr) auto; gap: 20px; padding: 22px; }
.info { display: grid; gap: 5px; overflow-wrap: anywhere; }
.time { display: flex; flex-wrap: wrap; gap: 0 12px; color: var(--color-heading); }
.time span { font-weight: 600; white-space: nowrap; }
.date {
  display: grid;
  place-content: center;
  justify-items: center;
  width: 70px;
  height: 78px;
  border-radius: 12px;
  background: var(--color-navy);
  color: var(--color-gold);
  text-transform: uppercase;
  font-size: .8rem;
  letter-spacing: .06em;
  font-weight: 700;
}
.date strong { font-size: 1.875rem; line-height: 1.1; color: var(--color-white); }
.past .date, .toSchedule .date { background: var(--color-pale); color: var(--color-navy); }
.past .date strong { color: inherit; }
svg { stroke: currentColor; stroke-width: 1.7; fill: none; stroke-linecap: round; }
a { display: inline-flex; gap: 8px; align-items: center; justify-content: center; min-height: 44px; }
.details { color: var(--color-navy); text-decoration: none; font-weight: 700; }
.details:hover { text-decoration: underline; }
.notice { justify-items: center; gap: 12px; padding: 48px 20px; text-align: center; }
.notice h2 { margin: 0; }
.notice p { max-width: 440px; }
.notice button { border: none; cursor: pointer; }
@media (max-width: 680px) {
  li { grid-template-columns: auto minmax(0, 1fr); padding: 16px; gap: 14px; }
  .date { width: 56px; height: 66px; align-self: start; }
  .date strong { font-size: 1.5rem; }
  li a { grid-column: 1 / -1; }
  .details { border-top: 1px solid var(--color-border); padding-top: 10px; }
}
</style>
