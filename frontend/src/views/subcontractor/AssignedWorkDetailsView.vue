<script setup lang="ts">
import SentQuote from "@/components/SentQuote.vue"
import QuoteReview from "@/components/QuoteReview.vue"
import { computed } from 'vue'
import { useQuoteDeliveryStatus } from '@/composables/useQuoteDeliveryStatus'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

const props = defineProps<{ siteEvaluationId: number }>()
const router = useRouter()
const store = useSiteEvaluationStore()
const { t, te, d, locale } = useI18n()
const { deliveryStatus, markSent } = useQuoteDeliveryStatus()

const {
  evaluation: work,
  loading,
  loadError,
  unavailable,
  noLongerAssigned,
} = useAssignedSiteEvaluation(
  () => props.siteEvaluationId,
  { showCompleted: true },
)

const canRecord = computed(
  () => work.value?.id === props.siteEvaluationId && work.value.status === 'IN_PROGRESS',
)

const completedRecord = computed(() => work.value?.completedRecord)
const quoteOutcome = computed(() => completedRecord.value?.quoteOutcome)

const failureCode = computed(() => quoteOutcome.value?.failureCode ?? null)

const failureDetail = computed(() => {
  const trimmed = quoteOutcome.value?.failureDetail?.trim()
  return trimmed ? trimmed : null
})

const localizedFilmLabel = computed(() => {
  const film = failureDetail.value
  if (!film) return null

  const key = `surfaceEvaluation.films.${film}`
  return te(key) ? t(key) : film
})

const failureMessage = computed(() => {
  switch (failureCode.value) {
    case 'MISSING_FILM_PRICE':
      if (failureDetail.value) {
        return t('surfaceEvaluation.result.missingFilmPriceForFilm', {
          film: localizedFilmLabel.value ?? failureDetail.value,
        })
      }
      return t('surfaceEvaluation.result.missingFilmPrice')

    case 'MISSING_LABOUR_RATE':
      return t('surfaceEvaluation.result.missingLabourRate')

    case 'QUOTE_CALCULATION_FAILED':
      return t('surfaceEvaluation.result.genericCalculationFailure')

    default:
      return t('subcontractorWork.quoteFailed')
  }
})

const phone = computed(() =>
  work.value?.clientPhone.replace(/^(\d{3})(\d{3})(\d{4})$/, '$1 $2-$3'),
)

function formatCurrency(amount: number): string {
  return new Intl.NumberFormat(locale.value === 'fr' ? 'fr-CA' : 'en-CA', {
    style: 'currency',
    currency: 'CAD',
  }).format(amount)
}

function recordEvaluation() {
  if (!canRecord.value) return

  store.start(props.siteEvaluationId)

  void router.push({
    name: 'subcontractor-surface-evaluation',
    params: { siteEvaluationId: props.siteEvaluationId },
  })
}
</script>

<template>
  <div class="owner-main detail-page">
    <h1>{{ t('surfaceEvaluation.workDetails.title') }}</h1>

    <StatusNotice
      v-if="loading"
      :title="t('surfaceEvaluation.load.loading')"
      data-test="detail-loading"
    />

    <StatusNotice
      v-else-if="unavailable"
      :title="t(noLongerAssigned
        ? 'surfaceEvaluation.workDetails.notAssigned'
        : 'surfaceEvaluation.unavailable.warning')"
      tone="error"
      data-test="detail-load-error"
    />

    <StatusNotice
      v-else-if="loadError"
      tone="error"
      :title="t(loadError)"
      data-test="detail-load-error"
    />

    <template v-else-if="work">
      <div class="owner-page-heading">
        <p>
          {{ t('surfaceEvaluation.workDetails.context', {
            id: work.quoteRequestId,
            client: work.clientName,
            city: work.city,
          }) }}
        </p>
      </div>

      <p class="instructions">{{ t('surfaceEvaluation.workDetails.intro') }}</p>

      <article class="owner-card visit-summary" data-test="detail-card">
        <h2>{{ t('surfaceEvaluation.workDetails.evaluation', { id: work.quoteRequestId }) }}</h2>

        <div>
          <p>
            {{ t(canRecord
              ? 'surfaceEvaluation.workDetails.pending'
              : deliveryStatus(quoteOutcome)) }}
            ·
            {{ t('surfaceEvaluation.workDetails.at', { client: work.clientName }) }}
          </p>

          <p>
            <time :datetime="work.startsAt">
              {{ d(new Date(work.startsAt), 'submittedAt') }}
            </time>
          </p>

          <p v-if="completedRecord?.completedAt">
            {{ t('surfaceEvaluation.workDetails.completed') }}
            ·
            <time :datetime="completedRecord.completedAt">
              {{ d(new Date(completedRecord.completedAt), 'submittedAt') }}
            </time>
          </p>

          <p>
            {{ t('surfaceEvaluation.address', {
              street: work.street,
              city: work.city,
              province: work.province,
              postalCode: work.postalCode,
            }) }}
            ·
            <a :href="`tel:${work.clientPhone}`" data-test="detail-phone">
              {{ phone }}
            </a>
          </p>
        </div>
      </article>

      <section
        v-if="completedRecord"
        class="visit"
        aria-labelledby="completed-evaluation-title"
        data-test="completed-evaluation"
      >
        <h2 id="completed-evaluation-title">
          {{ t('subcontractorWork.completedDetails') }}
        </h2>

        <div class="detail-list">
          <p>
            <strong>{{ t('surfaceEvaluation.installation.difficulty') }}:</strong>
            {{ completedRecord.installationDifficulty }}
          </p>

          <p>
            <strong>{{ t('surfaceEvaluation.installation.hours') }}:</strong>
            {{ completedRecord.expectedWorkHours }}
          </p>

          <div v-if="completedRecord.siteNotes">
            <strong>{{ t('surfaceEvaluation.installation.notes') }}:</strong>
            <p>{{ completedRecord.siteNotes }}</p>
          </div>
        </div>

        <div class="measurements">
          <h3>{{ t('surfaceEvaluation.recorded') }}</h3>

          <article
            v-for="(measurement, index) in completedRecord.windowMeasurements"
            :key="measurement.id"
            class="measurement-card"
          >
            <h4>
              {{ t('surfaceEvaluation.rowTitle', { row: index + 1 }) }}
            </h4>

            <p>{{ measurement.location }}</p>

            <p>
              {{ t('surfaceEvaluation.fields.width.label') }}:
              {{ measurement.width }}
            </p>

            <p>
              {{ t('surfaceEvaluation.fields.height.label') }}:
              {{ measurement.height }}
            </p>

            <p>
              {{ t('surfaceEvaluation.fields.quantity.label') }}:
              {{ measurement.quantity }}
            </p>

            <p>
              {{ t('surfaceEvaluation.fields.recommendedFilm.label') }}:
              {{ t(`surfaceEvaluation.films.${measurement.recommendedFilm}`) }}
            </p>

            <p>
              {{ t('surfaceEvaluation.material', {
                amount: measurement.materialAmount,
                unit: measurement.materialUnit,
              }) }}
            </p>
          </article>
        </div>
      </section>

      <section
        v-if="quoteOutcome"
        class="visit quote-section"
        aria-labelledby="quote-title"
        data-test="quote-outcome"
      >
        <h2 id="quote-title">
          {{ t('subcontractorWork.quoteTitle') }}
        </h2>

        <SentQuote v-if="quoteOutcome.sentQuote" :quote="quoteOutcome.sentQuote" />
        <template v-else-if="quoteOutcome.status === 'DRAFT_READY' && quoteOutcome.draftQuote">
          <QuoteReview :key="quoteOutcome.draftQuote.quoteId" :quote-id="quoteOutcome.draftQuote.quoteId" :client="work?.clientName" @sent="markSent">
            <div class="quote-success">
              <h3>{{ t('subcontractorWork.quoteReady') }}</h3>

              <p>{{ t('subcontractorWork.quoteReadyHelp') }}</p>

              <dl class="quote-details">
                <div>
                  <dt>{{ t('subcontractorWork.quoteId') }}</dt>
                  <dd>{{ quoteOutcome.draftQuote.quoteId }}</dd>
                </div>

                <div>
                  <dt>{{ t('subcontractorWork.quoteTotal') }}</dt>
                  <dd>{{ formatCurrency(quoteOutcome.draftQuote.totalAmount) }}</dd>
                </div>

                <div>
                  <dt>{{ t('subcontractorWork.quoteStatus') }}</dt>
                  <dd>{{ t('subcontractorWork.draft') }}</dd>
                </div>
              </dl>

              <p class="quote-notice">
                {{ t('subcontractorWork.quoteNotSent') }}
              </p>
            </div>
          </QuoteReview>
        </template>

        <template v-else-if="quoteOutcome.status === 'CALCULATION_FAILED'">
          <StatusNotice
            tone="error"
            :title="t('subcontractorWork.quoteFailed')"
          />

          <p>{{ failureMessage }}</p>

          <p v-if="failureCode" class="failure-code">
            {{ t('surfaceEvaluation.result.failureCode') }}:
            {{ failureCode }}
          </p>
        </template>

        <p v-else>
          {{ t('subcontractorWork.quoteUnknown') }}
        </p>
      </section>

      <section v-if="canRecord" class="visit" aria-labelledby="visit-title">
        <h2 id="visit-title">
          {{ t('surfaceEvaluation.workDetails.visitTitle') }}
        </h2>

        <p>{{ t('surfaceEvaluation.workDetails.visitHelp') }}</p>

        <button type="button" class="owner-button" @click="recordEvaluation">
          {{ t('surfaceEvaluation.workDetails.record') }}
        </button>
      </section>
    </template>

    <RouterLink
      :to="{ name: 'subcontractor-work' }"
      class="owner-button owner-button--secondary back"
      data-test="detail-back"
    >
      {{ t('surfaceEvaluation.backToWork') }}
    </RouterLink>
  </div>
</template>

<style scoped>
.detail-page {
  gap: var(--space-32);
  padding-block: var(--space-80);
  overflow-wrap: anywhere;
}

.detail-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.visit,
.visit-summary {
  display: grid;
  gap: var(--space-12);
}

.visit-summary {
  border: 0;
}

.visit {
  padding: var(--space-24);
  border-radius: var(--radius-control);
  background: var(--color-pale);
}

.instructions,
.visit p,
.visit-summary div {
  color: var(--color-text-muted);
}

.visit-summary a {
  color: inherit;
}

.visit .owner-button {
  width: min(320px, 100%);
}

.detail-list,
.measurements {
  display: grid;
  gap: var(--space-12);
}

.measurement-card {
  padding: var(--space-16);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-background);
}

.measurement-card h4 {
  margin-bottom: var(--space-8);
}

.quote-success {
  display: grid;
  gap: var(--space-12);
}

.quote-details {
  display: grid;
  gap: var(--space-12);
}

.quote-details div {
  display: flex;
  justify-content: space-between;
  gap: var(--space-16);
}

.quote-details dd {
  font-weight: 600;
  text-align: right;
}

.quote-notice {
  font-weight: 600;
}

.failure-code {
  font-size: 0.875rem;
}

.back {
  justify-self: start;
  width: min(340px, 100%);
  min-height: 44px;
}

@media (max-width: 700px) {
  .detail-page {
    gap: var(--space-24);
    padding-block: var(--space-24);
  }

  .visit .owner-button,
  .back {
    width: 100%;
  }

  .quote-details div {
    flex-direction: column;
    gap: var(--space-4);
  }

  .quote-details dd {
    text-align: left;
  }
}
</style>