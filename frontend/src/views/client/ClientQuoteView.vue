<!--
  US-18 (RFS-19): a signed-in Client reads their sent quote and approves it.
  The API checks that the quote's request was sent from one of the Client's verified emails (AC 6).
-->
<script setup lang="ts">
import { computed, inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import FormPage from '@/components/FormPage.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { approveMyQuote, getMyQuote } from '@/services/clientQuoteService'
import type { ClientQuote } from '@/types/clientQuote'

const props = defineProps<{ quoteId: number }>()

const { t, locale } = useI18n()
const session = inject(accountSessionKey, null)

type State = 'loading' | 'found' | 'denied' | 'not-found' | 'error'
const state = ref<State>('loading')
const quote = ref<ClientQuote | null>(null)
const approving = ref(false)
// A message after a refused approval: already answered (AC 4) or try again later (AC 5)
const approvalError = ref<'notOpen' | 'tryLater' | null>(null)

async function load() {
  try {
    const token = await requireAccountToken(session)
    quote.value = await getMyQuote(props.quoteId, token, locale.value)
    state.value = 'found'
  } catch (error) {
    const kind = error instanceof ApiError ? error.kind : 'server'
    state.value = kind === 'permission' ? 'denied' : kind === 'not-found' ? 'not-found' : 'error'
  }
}

onMounted(load)

async function approve() {
  if (approving.value || !quote.value) return
  approving.value = true
  approvalError.value = null
  try {
    const token = await requireAccountToken(session)
    quote.value = await approveMyQuote(props.quoteId, token, locale.value)
  } catch (error) {
    const apiError = error instanceof ApiError ? error : null
    if (apiError?.kind === 'permission') {
      state.value = 'denied'
    } else if (apiError?.kind === 'expired') {
      // AC 3: the quote is now EXPIRED; reload it so the page shows why
      await load()
    } else if (apiError?.code === 'clientQuote.notOpen') {
      // AC 4: show its current status, nothing changed
      approvalError.value = 'notOpen'
      await load()
    } else {
      // AC 5: the quote stays SENT, the Client can try again
      approvalError.value = 'tryLater'
    }
  } finally {
    approving.value = false
  }
}

function longDate(value: string) {
  return new Intl.DateTimeFormat(locale.value, { dateStyle: 'long' }).format(new Date(value))
}

function money(value: number) {
  return new Intl.NumberFormat(`${locale.value}-CA`, { style: 'currency', currency: 'CAD' }).format(value)
}

function area(value: number) {
  return new Intl.NumberFormat(locale.value, { maximumFractionDigits: 2 }).format(value)
}

const status = computed(() => quote.value?.status)
</script>

<template>
  <FormPage>
    <template #heading>
      <h1 id="client-quote-title">{{ t('clientQuote.title') }}</h1>
    </template>

    <p v-if="state === 'loading'" role="status" data-test="client-quote-loading">{{ t('clientQuote.loading') }}</p>

    <!-- AC 6: no quote data at all -->
    <div v-else-if="state === 'denied'" role="alert" data-test="client-quote-denied">
      <p>{{ t('clientQuote.denied') }}</p>
    </div>

    <p v-else-if="state === 'not-found'" role="alert" data-test="client-quote-not-found">
      {{ t('clientQuote.notFound') }}
    </p>

    <p v-else-if="state === 'error'" role="alert" data-test="client-quote-error">{{ t('clientQuote.loadError') }}</p>

    <section v-else-if="quote" aria-labelledby="client-quote-title" data-test="client-quote">
      <p class="status-line">
        <span :class="['chip', status?.toLowerCase()]" data-test="client-quote-status">
          {{ t(`clientQuote.status.${status}`) }}
        </span>
        <span data-test="client-quote-sent">{{ t('tracking.quote.sentOn', { date: longDate(quote.sentAt) }) }}</span>
        <strong data-test="client-quote-expires">
          {{ t('tracking.quote.validUntil', { date: longDate(quote.expiresAt) }) }}
        </strong>
      </p>

      <div class="table-scroll">
        <table>
          <thead>
            <tr>
              <th scope="col">{{ t('tracking.quote.film') }}</th>
              <th scope="col" class="number">{{ t('tracking.quote.area') }}</th>
              <th scope="col" class="number">{{ t('tracking.quote.pricePerSqm') }}</th>
              <th scope="col" class="number">{{ t('tracking.quote.amount') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(line, index) in quote.lines" :key="index" data-test="client-quote-line">
              <td>{{ t(`surfaceEvaluation.films.${line.filmType}`) }}</td>
              <td class="number">{{ area(line.areaSqm) }} m²</td>
              <td class="number">{{ money(line.pricePerSqm) }}</td>
              <td class="number">{{ money(line.lineTotal) }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <dl class="totals">
        <div><dt>{{ t('tracking.quote.labour') }}</dt><dd>{{ money(quote.labourAmount) }}</dd></div>
        <div><dt>{{ t('tracking.quote.subtotal') }}</dt><dd>{{ money(quote.subtotal) }}</dd></div>
        <div><dt>{{ t('tracking.quote.gst') }}</dt><dd>{{ money(quote.gstAmount) }}</dd></div>
        <div><dt>{{ t('tracking.quote.qst') }}</dt><dd>{{ money(quote.qstAmount) }}</dd></div>
        <div class="total">
          <dt>{{ t('tracking.quote.total') }}</dt>
          <dd data-test="client-quote-total">{{ money(quote.totalAmount) }}</dd>
        </div>
      </dl>

      <p v-if="approvalError" role="alert" class="notice" data-test="client-quote-approval-error">
        {{ t(`clientQuote.approvalErrors.${approvalError}`) }}
      </p>

      <!-- AC 1: only a SENT quote can be approved -->
      <button
        v-if="status === 'SENT'"
        type="button"
        class="approve"
        :disabled="approving"
        data-test="client-quote-approve"
        @click="approve"
      >
        {{ approving ? t('clientQuote.approving') : t('clientQuote.approve') }}
      </button>

      <!-- AC 2: the new status and the next step -->
      <div v-else-if="status === 'ACCEPTED'" role="status" class="confirmation" data-test="client-quote-accepted">
        <p>
          <strong>{{ t('clientQuote.acceptedOn', { date: longDate(quote.respondedAt ?? quote.sentAt) }) }}</strong>
        </p>
        <RouterLink v-if="quote.installationScheduled" :to="{ name: 'client-dashboard' }" class="schedule-link">
          {{ t('myAppointments.title') }}
        </RouterLink>
        <template v-else>
          <p data-test="client-quote-next-step">{{ t('clientQuote.nextStep') }}</p>
          <RouterLink :to="{ name: 'client-schedule', params: { quoteId: quote.quoteId } }" class="schedule-link">
            {{ t('installation.link') }}
          </RouterLink>
        </template>
      </div>

      <!-- AC 3: too late, a new request is needed -->
      <div v-else-if="status === 'EXPIRED'" role="alert" class="notice" data-test="client-quote-expired">
        <p>{{ t('clientQuote.expired') }}</p>
        <RouterLink :to="{ name: 'quote-request' }">{{ t('clientQuote.newRequest') }}</RouterLink>
      </div>
    </section>
  </FormPage>
</template>

<style scoped>
h1 {
  color: var(--color-heading);
}

.status-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 16px;
  margin-bottom: 16px;
  color: var(--color-heading);
}

.chip {
  padding: 4px 10px;
  border-radius: 999px;
  font-weight: 600;
  background: #e7ecef;
  color: #142f43;
}

.chip.accepted {
  background: #dff1e3;
  color: #1d5a2c;
}

.chip.expired {
  background: #f7e3e1;
  color: #7a231b;
}

.table-scroll {
  overflow-x: auto;
}

table {
  width: 100%;
  border-collapse: collapse;
}

th,
td {
  padding: 8px 6px;
  text-align: left;
  border-bottom: 1px solid #dfe3e6;
}

.number {
  text-align: right;
  white-space: nowrap;
}

.totals {
  margin: 16px 0 0 auto;
  max-width: 320px;
}

.totals div {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 4px 0;
}

.totals dd {
  margin: 0;
}

.totals .total {
  border-top: 2px solid #142f43;
  margin-top: 4px;
  padding-top: 8px;
  font-weight: 700;
}

.approve {
  margin-top: 24px;
  width: 100%;
  min-height: 48px;
  border: 0;
  border-radius: 6px;
  background: #c7a66a;
  color: #142f43;
  font-weight: 700;
  font-size: 1rem;
  cursor: pointer;
}

.approve:disabled {
  opacity: 0.7;
  cursor: wait;
}

.approve:focus-visible {
  outline: 3px solid #142f43;
  outline-offset: 2px;
}

.confirmation,
.notice {
  margin-top: 24px;
  padding: 12px 16px;
  border-radius: 6px;
}

.schedule-link {
  display: inline-block;
  margin-top: 12px;
  padding: 12px 20px;
  color: var(--color-text-inverse);
  background: var(--color-primary);
  border-radius: var(--radius-control);
  font-weight: 700;
}

.confirmation {
  background: #dff1e3;
  color: #1d5a2c;
}

.notice {
  background: #fbefe0;
  color: #5e3a0c;
}
</style>
