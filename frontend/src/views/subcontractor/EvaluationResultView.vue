<script setup lang="ts">
import SentQuote from "@/components/SentQuote.vue"
import QuoteReview from "@/components/QuoteReview.vue"
import { computed, inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useQuoteDeliveryStatus } from '@/composables/useQuoteDeliveryStatus'
import { useRoute } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError } from '@/services/api'
import { SiteEvaluationApiService } from '@/services/siteEvaluationApiService'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import type { AssignedWork, QuoteOutcomeStatus } from '@/types/subcontractorWork'

const route = useRoute()
const { locale, t } = useI18n()
const { deliveryStatus, markSent } = useQuoteDeliveryStatus()
const session = inject(accountSessionKey, null)
const store = useSiteEvaluationStore()

const siteEvaluationId = Number(route.params.siteEvaluationId)
const work = ref<AssignedWork | null>(null)
const loading = ref(true)
const loadError = ref(false)

const submission = computed(() =>
  store.savedResult?.siteEvaluationId === siteEvaluationId
    ? store.savedResult.result
    : null,
)

const outcome = computed<QuoteOutcomeStatus | null>(() => {
  if (submission.value) {
    return submission.value.outcome === 'SAVED_QUOTE_READY'
      ? 'DRAFT_READY'
      : 'CALCULATION_FAILED'
  }

  return work.value?.completedRecord?.quoteOutcome?.status ?? null
})

const draftQuote = computed(() => {
  const current = work.value?.completedRecord?.quoteOutcome?.draftQuote
  if (current) return current
  if (submission.value?.outcome === 'SAVED_QUOTE_READY') {
    return submission.value.draftQuote
  }

  return null
})

const formattedTotal = computed(() => {
  if (draftQuote.value?.totalAmount == null) return ''

  return new Intl.NumberFormat(locale.value, {
    style: 'currency',
    currency: 'CAD',
  }).format(draftQuote.value.totalAmount)
})

onMounted(async () => {
  if (!Number.isInteger(siteEvaluationId) || siteEvaluationId <= 0) {
    loadError.value = true
    loading.value = false
    return
  }

  try {
    const api = new SiteEvaluationApiService(session, locale.value)
    work.value = await api.open(siteEvaluationId)
  } catch (error) {
    loadError.value = true
    if (error instanceof ApiError) {
      // The page still reports that the saved result could not be loaded.
      console.error('Unable to load the completed site evaluation:', error.message)
    }
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="owner-main evaluation-result-page">
    <header>
      <p class="owner-badge">{{ t(!loading && (submission || work?.completedRecord)
        ? deliveryStatus(work?.completedRecord?.quoteOutcome, draftQuote?.quoteId)
        : 'surfaceEvaluation.result.completedBadge') }}</p>
      <h1>{{ t('surfaceEvaluation.result.title') }}</h1>
      <p>{{ t('surfaceEvaluation.result.intro') }}</p>
    </header>

    <StatusNotice
      v-if="loading"
      :title="t('surfaceEvaluation.load.loading')"
    />

<StatusNotice
  v-else-if="loadError && !submission"
  :title="t('surfaceEvaluation.result.loadError')"
  tone="error"
/>
    <template v-else>
      <section class="owner-card result-card">
        <SentQuote
          v-if="work?.completedRecord?.quoteOutcome.sentQuote"
          :quote="work.completedRecord.quoteOutcome.sentQuote"
        />
        <template v-else-if="outcome === 'DRAFT_READY' && draftQuote">
          <QuoteReview :key="draftQuote.quoteId" :quote-id="draftQuote.quoteId" :client="work?.clientName" @sent="markSent">
            <p class="result-status result-status--success">
              {{ t('surfaceEvaluation.result.quoteReady') }}
            </p>

            <h2>{{ t('surfaceEvaluation.result.draftTitle') }}</h2>

            <dl>
              <div>
                <dt>{{ t('surfaceEvaluation.result.quoteNumber') }}</dt>
                <dd>#{{ draftQuote.quoteId }}</dd>
              </div>
              <div>
                <dt>{{ t('surfaceEvaluation.result.total') }}</dt>
                <dd>{{ formattedTotal }}</dd>
              </div>
              <div>
                <dt>{{ t('surfaceEvaluation.result.quoteStatus') }}</dt>
                <dd>{{ t('subcontractorWork.draft') }}</dd>
              </div>
            </dl>

            <p>{{ t('surfaceEvaluation.result.reviewNotice') }}</p>
          </QuoteReview>
        </template>

        <template v-else-if="outcome === 'CALCULATION_FAILED'">
          <p class="result-status result-status--warning">
            {{ t('surfaceEvaluation.result.saved') }}
          </p>

          <h2>{{ t('surfaceEvaluation.result.calculationFailedTitle') }}</h2>
          <p>{{ t('surfaceEvaluation.result.calculationFailedMessage') }}</p>
        </template>

        <template v-else>
          <p class="result-status">
            {{ t('surfaceEvaluation.result.saved') }}
          </p>

          <h2>{{ t('surfaceEvaluation.result.pendingTitle') }}</h2>
          <p>{{ t('surfaceEvaluation.result.pendingMessage') }}</p>
        </template>
      </section>

      <RouterLink
        :to="{ name: 'subcontractor-work' }"
        class="owner-button"
        data-test="result-back-to-work"
      >
        {{ t('surfaceEvaluation.backToWork') }}
      </RouterLink>
    </template>
  </main>
</template>

<style scoped>
.evaluation-result-page {
  gap: var(--space-24);
  padding-block: var(--space-80);
  overflow-wrap: anywhere;
}

.evaluation-result-page header {
  display: grid;
  gap: var(--space-12);
}

.evaluation-result-page h1 {
  margin: 0;
}

.result-card {
  display: grid;
  gap: var(--space-16);
}

.result-card h2 {
  font-size: var(--font-size-h3);
}

.result-card dl {
  display: grid;
  gap: var(--space-12);
  margin: 0;
}

.result-card dl div {
  display: flex;
  justify-content: space-between;
  gap: var(--space-16);
  border-bottom: 1px solid var(--color-border);
  padding-bottom: var(--space-8);
}

.result-card dt {
  color: var(--color-text-muted);
}

.result-card dd {
  margin: 0;
  font-weight: 600;
  text-align: right;
}

.result-status {
  font-weight: 600;
}

.result-status--success {
  color: var(--color-success, #237a45);
}

.result-status--warning {
  color: var(--color-warning, #9a6700);
}

@media (max-width: 700px) {
  .evaluation-result-page {
    padding-block: var(--space-24);
  }
}
</style>
