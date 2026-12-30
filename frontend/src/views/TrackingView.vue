<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ApiError } from '@/services/quoteRequestService'
import { getTrackedRequest } from '@/services/trackingService'
import { trackingSteps, type TrackedRequest } from '@/types/tracking'
import { site } from '@/content/landing'

// The token comes from the address /track/:token (see router/index.ts)
const props = defineProps<{ token: string }>()

const { t, locale } = useI18n()

// One state at a time: loading, then found, expired, invalid or error
type State = 'loading' | 'found' | 'expired' | 'invalid' | 'error'
const state = ref<State>('loading')
const request = ref<TrackedRequest | null>(null)

onMounted(async () => {
  try {
    request.value = await getTrackedRequest(props.token, locale.value)
    state.value = 'found'
  } catch (error) {
    const kind = error instanceof ApiError ? error.kind : 'server'
    state.value = kind === 'expired' || kind === 'invalid' ? kind : 'error'
  }
})

// For example "4 décembre 2026" or "December 4, 2026"
function longDate(value: string) {
  return new Intl.DateTimeFormat(locale.value, { dateStyle: 'long' }).format(new Date(value))
}

// For example "10 h 00" or "10:00 AM", in the Visitor's time zone
function time(value: string) {
  return new Intl.DateTimeFormat(locale.value, { timeStyle: 'short' }).format(new Date(value))
}

// For example "1 234,56 $" or "$1,234.56" (US-28 AC 3: amounts in Canadian dollars).
// The Canadian locales write "$" and not "CA$" or "$CA".
function money(value: number) {
  return new Intl.NumberFormat(`${locale.value}-CA`, { style: 'currency', currency: 'CAD' }).format(value)
}

function area(value: number) {
  return new Intl.NumberFormat(locale.value, { maximumFractionDigits: 2 }).format(value)
}

const requestedOn = computed(() => (request.value ? longDate(request.value.requestedAt) : ''))

// US-28 AC 1: the steps before the current one are done, the next ones are still to come
const currentStepIndex = computed(() =>
  request.value ? trackingSteps.indexOf(request.value.step as (typeof trackingSteps)[number]) : -1,
)
function stepState(index: number) {
  if (index < currentStepIndex.value) return 'done'
  return index === currentStepIndex.value ? 'current' : 'upcoming'
}

// US-28 AC 2: "15 mars 2027, 10 h 00 – 12 h 00"
const appointment = computed(() => {
  const found = request.value
  if (!found?.evaluationStartsAt) return ''
  const end = found.evaluationEndsAt ? ` – ${time(found.evaluationEndsAt)}` : ''
  return `${longDate(found.evaluationStartsAt)}, ${time(found.evaluationStartsAt)}${end}`
})
</script>

<template>
  <main class="tracking">
    <p v-if="state === 'loading'" role="status" data-test="tracking-loading">
      {{ t('tracking.loading') }}
    </p>

    <section v-else-if="state === 'found' && request" class="card" aria-labelledby="tracking-title" data-test="tracking-found">
      <div class="accent" aria-hidden="true"></div>
      <h1 id="tracking-title">{{ t('tracking.title') }}</h1>

      <dl class="details">
        <div>
          <dt>{{ t('tracking.reference') }}</dt>
          <dd data-test="tracking-reference">{{ request.quoteRequestId }}</dd>
        </div>
        <div>
          <dt>{{ t('tracking.requestedOn') }}</dt>
          <dd data-test="tracking-date">{{ requestedOn }}</dd>
        </div>
        <div>
          <dt>{{ t('tracking.projectType') }}</dt>
          <dd data-test="tracking-project-type">{{ t(`form.projectTypes.${request.projectType}`) }}</dd>
        </div>
        <div>
          <dt>{{ t('tracking.status') }}</dt>
          <dd>
            <strong class="status" :class="{ cancelled: request.step === 'CANCELLED' }" data-test="tracking-status">
              {{ t(`tracking.steps.${request.step}`) }}
            </strong>
          </dd>
        </div>
        <!-- US-28 AC 1 -->
        <div>
          <dt>{{ t('tracking.lastChanged') }}</dt>
          <dd data-test="tracking-last-changed">{{ longDate(request.lastChangedAt) }}</dd>
        </div>
      </dl>

      <!-- US-28 AC 1: where the request is, among the 4 steps -->
      <section v-if="request.step !== 'CANCELLED'" class="progress" aria-labelledby="tracking-progress-title">
        <h2 id="tracking-progress-title">{{ t('tracking.progressTitle') }}</h2>
        <ol class="steps" data-test="tracking-steps">
          <li
            v-for="(step, index) in trackingSteps"
            :key="step"
            :class="stepState(index)"
            :aria-current="stepState(index) === 'current' ? 'step' : undefined"
            :data-test="`tracking-step-${step}`"
          >
            <span class="step-marker" aria-hidden="true">{{ stepState(index) === 'done' ? '✓' : index + 1 }}</span>
            <span class="step-label">{{ t(`tracking.steps.${step}`) }}</span>
            <span v-if="stepState(index) === 'done'" class="visually-hidden">{{ t('tracking.stepDone') }}</span>
          </li>
        </ol>
      </section>

      <!-- US-28 AC 2: the site evaluation appointment -->
      <section v-if="appointment" class="block" aria-labelledby="tracking-appointment-title" data-test="tracking-appointment">
        <h2 id="tracking-appointment-title">{{ t('tracking.appointmentTitle') }}</h2>
        <p class="appointment">{{ appointment }}</p>
      </section>

      <!-- US-28 AC 4: a quote that is not sent yet shows no amounts -->
      <p v-if="request.step === 'QUOTE_IN_PREPARATION'" class="block note" data-test="tracking-quote-preparing">
        {{ t('tracking.quotePreparing') }}
      </p>

      <!-- US-28 AC 3: the sent quote, line by line, with the taxes -->
      <section v-if="request.quote" class="block" aria-labelledby="tracking-quote-title" data-test="tracking-quote">
        <h2 id="tracking-quote-title">{{ t('tracking.quote.title') }}</h2>
        <p class="quote-dates">
          <span data-test="tracking-quote-sent">{{ t('tracking.quote.sentOn', { date: longDate(request.quote.sentAt) }) }}</span>
          <strong data-test="tracking-quote-expires">
            {{ t('tracking.quote.validUntil', { date: longDate(request.quote.expiresAt) }) }}
          </strong>
        </p>
        <div class="table-scroll">
          <table class="quote">
            <caption class="visually-hidden">{{ t('tracking.quote.title') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('tracking.quote.film') }}</th>
                <th scope="col" class="number">{{ t('tracking.quote.area') }}</th>
                <th scope="col" class="number">{{ t('tracking.quote.pricePerSqm') }}</th>
                <th scope="col" class="number">{{ t('tracking.quote.amount') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(line, index) in request.quote.lines" :key="index" data-test="tracking-quote-line">
                <td>{{ t(`surfaceEvaluation.films.${line.filmType}`) }}</td>
                <td class="number">{{ area(line.areaSqm) }} m²</td>
                <td class="number">{{ money(line.pricePerSqm) }}</td>
                <td class="number">{{ money(line.lineTotal) }}</td>
              </tr>
              <tr data-test="tracking-quote-labour">
                <td colspan="3">{{ t('tracking.quote.labour') }}</td>
                <td class="number">{{ money(request.quote.labourAmount) }}</td>
              </tr>
            </tbody>
            <tfoot>
              <tr>
                <th scope="row" colspan="3">{{ t('tracking.quote.subtotal') }}</th>
                <td class="number" data-test="tracking-quote-subtotal">{{ money(request.quote.subtotal) }}</td>
              </tr>
              <tr>
                <th scope="row" colspan="3">{{ t('tracking.quote.gst') }}</th>
                <td class="number" data-test="tracking-quote-gst">{{ money(request.quote.gstAmount) }}</td>
              </tr>
              <tr>
                <th scope="row" colspan="3">{{ t('tracking.quote.qst') }}</th>
                <td class="number" data-test="tracking-quote-qst">{{ money(request.quote.qstAmount) }}</td>
              </tr>
              <tr class="total">
                <th scope="row" colspan="3">{{ t('tracking.quote.total') }}</th>
                <td class="number" data-test="tracking-quote-total">{{ money(request.quote.totalAmount) }}</td>
              </tr>
            </tfoot>
          </table>
        </div>

        <!-- US-18: a sent quote is approved from the Client's account (sign-in first if needed) -->
        <RouterLink
          v-if="request.quote.status === 'SENT'"
          class="approve-link"
          :to="{ name: 'client-quote', params: { quoteId: request.quote.quoteId } }"
          data-test="tracking-quote-approve"
        >
          {{ t('tracking.quote.signInToApprove') }}
        </RouterLink>
        <template v-else-if="request.quote.status === 'ACCEPTED'">
          <p class="accepted" data-test="tracking-quote-accepted">{{ t('tracking.quote.accepted') }}</p>
          <RouterLink
            class="approve-link"
            :to="{ name: 'client-schedule', params: { quoteId: request.quote.quoteId } }"
          >
            {{ t('installation.link') }}
          </RouterLink>
        </template>
      </section>
    </section>

    <!-- AC 3 and AC 4: expired or unknown link, with the company's contact to get a new link -->
    <section v-else class="card problem" aria-labelledby="tracking-problem-title" :data-test="`tracking-${state}`">
      <div class="accent problem-accent" aria-hidden="true"></div>
      <h1 id="tracking-problem-title">{{ t(`tracking.${state}.title`) }}</h1>
      <p class="message">{{ t(`tracking.${state}.message`) }}</p>

      <div v-if="state !== 'error'" class="contact" data-test="tracking-contact">
        <p>{{ t('tracking.contact') }}</p>
        <ul>
          <li>
            <a :href="site.phoneHref">{{ site.phone }}</a>
          </li>
          <li>
            <a :href="site.emailHref">{{ site.email }}</a>
          </li>
        </ul>
      </div>
    </section>
  </main>
</template>

<style scoped>
.tracking {
  width: 100%;
  max-width: 800px;
  margin-inline: auto;
}

.card {
  padding: clamp(24px, 5vw, 48px);

  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);

  background: var(--color-surface);
}

.accent {
  width: 48px;
  height: 4px;
  margin-bottom: 20px;

  border-radius: 999px;
  background: var(--color-gold);
}

.problem-accent {
  background: var(--color-error);
}

.details {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px 24px;

  margin-top: 28px;
}

dt {
  color: var(--color-text-muted);
  font-size: 14px;
}

dd {
  margin: 4px 0 0;

  color: var(--color-heading);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.status {
  display: inline-block;
  padding: 4px 12px;

  border-radius: 999px;

  background: var(--color-success-background);
  color: var(--color-success);
}

.status.cancelled {
  background: var(--color-background);
  color: var(--color-heading);
}

/* US-28 */
h2 {
  margin-bottom: 12px;
  color: var(--color-heading);
  font-size: 20px;
}

.progress,
.block {
  margin-top: 32px;
}

.steps {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.steps li {
  display: flex;
  flex-direction: column;
  gap: 8px;
  color: var(--color-text-muted);
  font-size: 14px;
}

.step-marker {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 2px solid var(--color-border-hover);
  border-radius: 999px;
  background: var(--color-surface);
  font-weight: 600;
}

.steps .done .step-marker {
  border-color: var(--color-success);
  background: var(--color-success);
  color: var(--color-surface);
}

.steps .current {
  color: var(--color-heading);
  font-weight: 600;
}

.steps .current .step-marker {
  border-color: var(--color-heading);
  background: var(--color-heading);
  color: var(--color-surface);
}

.appointment {
  color: var(--color-heading);
  font-weight: 600;
}

.note {
  padding: 16px;
  border-radius: var(--radius-control);
  background: var(--color-background);
  color: var(--color-heading);
}

.quote-dates {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  margin-bottom: 12px;
  color: var(--color-heading);
}

.approve-link {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  margin-top: 16px;
  padding: 0 18px;
  border-radius: 6px;
  background: #c7a66a;
  color: #142f43;
  font-weight: 700;
  text-decoration: none;
}

.approve-link:focus-visible {
  outline: 3px solid #142f43;
  outline-offset: 2px;
}

.accepted {
  margin-top: 16px;
  font-weight: 600;
  color: #1d5a2c;
}

.table-scroll {
  overflow-x: auto;
}

.quote {
  width: 100%;
  border-collapse: collapse;
  font-variant-numeric: tabular-nums;
}

.quote th,
.quote td {
  padding: 10px 8px;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-heading);
  text-align: left;
}

.quote thead th {
  color: var(--color-text-muted);
  font-size: 14px;
  font-weight: 600;
}

.quote tfoot th {
  font-weight: 400;
}

.quote .number {
  text-align: right;
  white-space: nowrap;
}

.quote .total th,
.quote .total td {
  border-bottom: 0;
  font-size: 18px;
  font-weight: 700;
}

.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}

.message {
  margin-top: 20px;
  color: var(--color-text-muted);
}

.contact {
  margin-top: 24px;
  padding: 16px;

  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);

  background: var(--color-background);
}

.contact ul {
  margin: 8px 0 0;
  padding-left: 20px;
}

.contact li {
  margin-top: 4px;
}

/* Phone (390 px): one column */
@media (max-width: 600px) {
  .details {
    grid-template-columns: minmax(0, 1fr);
  }

  /* the 4 steps one under the other */
  .steps {
    grid-template-columns: minmax(0, 1fr);
  }

  .steps li {
    flex-direction: row;
    align-items: center;
  }

  .quote th,
  .quote td {
    padding-inline: 4px;
    font-size: 14px;
  }
}
</style>
