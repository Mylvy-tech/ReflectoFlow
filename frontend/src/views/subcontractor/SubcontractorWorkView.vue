
<script setup lang="ts">
import SentQuote from "@/components/SentQuote.vue"
import QuoteReview from '@/components/QuoteReview.vue'
import { useQuoteDeliveryStatus } from '@/composables/useQuoteDeliveryStatus'
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import {
  dismissNotification,
  listMyNotifications,
  listMyWork,
  listMyCompletedWork,
} from '@/services/subcontractorWorkService'
import type { AssignedWork, WorkNotification } from '@/types/subcontractorWork'
import { formatPhone } from '@/utils/formatPhone'
import { formatAddress } from '@/utils/formatAddress'

const session = inject(accountSessionKey, null)
const { t, d, te, locale } = useI18n()
const { deliveryStatus, markSent } = useQuoteDeliveryStatus()

const work = ref<AssignedWork[]>([])
const completedWork = ref<AssignedWork[]>([])
const notifications = ref<WorkNotification[]>([])

const loading = ref(true)
const loadError = ref<string | null>(null)
const dismissError = ref(false)
const dismissing = ref<number | null>(null)

function loadErrorKey(error: unknown) {
  if (error instanceof ApiError && error.kind === 'permission') {
    return 'subcontractorWork.errors.permission'
  }

  if (error instanceof ApiError && error.kind === 'network') {
    return 'subcontractorWork.errors.network'
  }

  return 'subcontractorWork.errors.load'
}

async function load(retry = false) {
  loading.value = true
  loadError.value = null

  try {
    await session?.ensureLinked?.(retry)
    const token = await requireAccountToken(session)

    const [assigned, completed, unread] = await Promise.all([
      listMyWork(token, locale.value),
      listMyCompletedWork(token, locale.value),
      listMyNotifications(token, locale.value),
    ])

work.value = assigned.filter(item => item.status === 'IN_PROGRESS')
completedWork.value = completed.filter(item => item.status === 'COMPLETED')
    notifications.value = unread
  } catch (error) {
    loadError.value = loadErrorKey(error)
  } finally {
    loading.value = false
  }
}

async function dismiss(notification: WorkNotification) {
  if (dismissing.value !== null) return

  dismissing.value = notification.id
  dismissError.value = false

  try {
    const token = await requireAccountToken(session)
    await dismissNotification(notification.id, token, locale.value)

    notifications.value = notifications.value.filter(
      (item) => item.id !== notification.id,
    )
  } catch {
    dismissError.value = true
  } finally {
    dismissing.value = null
  }
}

function formatCurrency(amount: number) {
  return new Intl.NumberFormat(locale.value, {
    style: 'currency',
    currency: 'CAD',
  }).format(amount)
}

function formatNumber(value: number) {
  return new Intl.NumberFormat(locale.value, {
    maximumFractionDigits: 2,
  }).format(value)
}

function formatPercent(rate: number) {
  return new Intl.NumberFormat(locale.value, {
    style: 'percent',
    maximumFractionDigits: 3,
  }).format(rate)
}

onMounted(load)
</script>

<template>
  <div class="owner-main work-page">
    <div class="owner-page-heading">
      <p>{{ t('subcontractorWork.workspace') }}</p>
      <h1>{{ t('subcontractorWork.title') }}</h1>
    </div>

    <StatusNotice
      v-if="loading"
      :title="t('subcontractorWork.loading')"
      data-test="work-loading"
    />

    <StatusNotice
      v-else-if="loadError"
      tone="error"
      :title="t(loadError)"
      data-test="work-load-error"
    >
      <button type="button" @click="load(true)">
        {{ t('subcontractorWork.retry') }}
      </button>
    </StatusNotice>

    <template v-else>
      <!-- Notifications -->
      <section
        v-if="notifications.length"
        class="work-section"
        aria-labelledby="work-notifications-title"
      >
        <h2 id="work-notifications-title">
          {{ t('subcontractorWork.notificationsTitle') }}
        </h2>

        <p
          v-if="dismissError"
          class="owner-request-error"
          role="alert"
          data-test="work-dismiss-error"
        >
          {{ t('subcontractorWork.errors.dismiss') }}
        </p>

        <div
          v-for="notification in notifications"
          :key="notification.id"
          class="owner-notice owner-notice--warning work-notification"
          data-test="work-notification"
        >
          <p class="notice-title">
            {{ t(`subcontractorWork.notification.${notification.kind}`) }}
          </p>

          <p>{{ formatAddress(t, notification) }}</p>

          <p
            v-if="notification.kind === 'RESCHEDULED' && notification.newStartsAt"
          >
            <i18n-t
              keypath="subcontractorWork.notification.movedFromTo"
              scope="global"
            >
              <template #previous>
                <time :datetime="notification.previousStartsAt">
                  {{ d(new Date(notification.previousStartsAt), 'submittedAt') }}
                </time>
              </template>

              <template #next>
                <time :datetime="notification.newStartsAt">
                  {{ d(new Date(notification.newStartsAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>

          <p v-else>
            <i18n-t
              keypath="subcontractorWork.notification.wasPlannedOn"
              scope="global"
            >
              <template #date>
                <time :datetime="notification.previousStartsAt">
                  {{ d(new Date(notification.previousStartsAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>

          <button
            type="button"
            class="owner-button owner-button--secondary"
            :aria-busy="dismissing === notification.id"
            :disabled="dismissing !== null"
            data-test="work-dismiss"
            @click="dismiss(notification)"
          >
            {{ t('subcontractorWork.dismiss') }}
          </button>
        </div>
      </section>

      <!-- Upcoming work -->
      <section class="work-section" aria-labelledby="work-list-title">
        <h2 id="work-list-title">
          {{ t('subcontractorWork.upcoming') }}
        </h2>

        <StatusNotice
          v-if="work.length === 0"
          :title="t('subcontractorWork.empty')"
          data-test="work-empty"
        />

        <ul v-else class="work-list">
          <li v-for="item in work" :key="item.id" data-test="work-item">
            <RecordRow
              :title="item.clientName"
              :status="t('subcontractorWork.types.SITE_EVALUATION')"
            >
              <p>
                <time :datetime="item.startsAt">
                  {{ d(new Date(item.startsAt), 'submittedAt') }}
                </time>
              </p>
              <p>{{ formatAddress(t, item) }}</p>
              <p>
                <a :href="`tel:${item.clientPhone}`" data-test="work-phone">
                  {{ formatPhone(item.clientPhone) }}
                </a>
              </p>
            </RecordRow>

            <RouterLink
              :to="{
                name: 'subcontractor-site-evaluation',
                params: { siteEvaluationId: item.id },
              }"
              class="owner-button owner-button--secondary work-open"
            >
              {{ t('subcontractorWork.open') }}
            </RouterLink>
          </li>
        </ul>
      </section>

      <!-- Completed work -->
      <section
        class="work-section"
        aria-labelledby="completed-work-title"
      >
        <h2 id="completed-work-title">
          {{ t('subcontractorWork.completed') }}
        </h2>

        <StatusNotice
          v-if="completedWork.length === 0"
          :title="t('subcontractorWork.completedEmpty')"
          data-test="completed-work-empty"
        />

        <ul v-else class="work-list">
          <li
            v-for="item in completedWork"
            :key="item.id"
            data-test="completed-work-item"
          >
            <RecordRow
              :title="item.clientName"
              :status="t(item.quoteStatus === 'SENT'
                ? 'subcontractorWork.status.sent'
                : deliveryStatus(item.completedRecord?.quoteOutcome))"
            >
              <p>
                {{ formatAddress(t, item) }}
              </p>

              <p v-if="item.completedRecord?.completedAt">
                {{ t('subcontractorWork.completedAt') }}:
                <time :datetime="item.completedRecord.completedAt">
                  {{ d(new Date(item.completedRecord.completedAt), 'submittedAt') }}
                </time>
              </p>
            </RecordRow>

            <div
              v-if="item.completedRecord"
              class="completed-details"
              data-test="completed-details"
            >
              <h3>{{ t('subcontractorWork.completedDetails') }}</h3>

              <dl class="details-list">
                <div>
                  <dt>{{ t('subcontractorWork.installationDifficulty') }}</dt>
                  <dd>{{ item.completedRecord.installationDifficulty }}</dd>
                </div>

                <div>
                  <dt>{{ t('subcontractorWork.expectedWorkHours') }}</dt>
                  <dd>
                    {{ formatNumber(item.completedRecord.expectedWorkHours) }}
                    {{ t('subcontractorWork.hours') }}
                  </dd>
                </div>

                <div v-if="item.completedRecord.siteNotes">
                  <dt>{{ t('subcontractorWork.siteNotes') }}</dt>
                  <dd>{{ item.completedRecord.siteNotes }}</dd>
                </div>
              </dl>

              <!-- Window measurements -->
              <div class="measurement-section">
                <h3>{{ t('subcontractorWork.windowMeasurements') }}</h3>

                <p
                  v-if="item.completedRecord.windowMeasurements.length === 0"
                >
                  {{ t('subcontractorWork.noMeasurements') }}
                </p>

                <div
                  v-for="measurement in item.completedRecord.windowMeasurements"
                  :key="measurement.id"
                  class="measurement-card"
                  data-test="window-measurement"
                >
                  <h4>{{ measurement.location }}</h4>

                  <dl class="details-list">
                    <div>
                      <dt>{{ t('subcontractorWork.dimensions') }}</dt>
                      <dd>
                        {{ formatNumber(measurement.width) }} ×
                        {{ formatNumber(measurement.height) }} cm
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.quantity') }}</dt>
                      <dd>{{ measurement.quantity }}</dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.surfaceType') }}</dt>
                      <dd>{{ measurement.surfaceType }}</dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.recommendedFilm') }}</dt>
                      <dd>{{ te('surfaceEvaluation.films.' + measurement.recommendedFilm) ? t('surfaceEvaluation.films.' + measurement.recommendedFilm) : measurement.recommendedFilm }}</dd>
                    </div>

                    <div v-if="measurement.materialAmount !== null">
                      <dt>{{ t('subcontractorWork.materialAmount') }}</dt>
                      <dd>
                        {{ formatNumber(measurement.materialAmount) }}
                        {{ measurement.materialUnit }}
                      </dd>
                    </div>
                  </dl>
                </div>
              </div>

              <!-- Quote -->
              <div class="quote-section" data-test="quote-outcome">
                <h3>{{ t('subcontractorWork.quoteTitle') }}</h3>

                <SentQuote
                  v-if="item.completedRecord.quoteOutcome.sentQuote"
                  :quote="item.completedRecord.quoteOutcome.sentQuote"
                />
                <QuoteReview
                  v-else-if="
                    item.completedRecord.quoteOutcome.status === 'DRAFT_READY' &&
                    item.completedRecord.quoteOutcome.draftQuote
                  "
                  :key="item.completedRecord.quoteOutcome.draftQuote.quoteId"
                  :quote-id="item.completedRecord.quoteOutcome.draftQuote.quoteId"
                  @sent="markSent"
                  :client="item.clientName"
                >
                  <p class="quote-status">
                    {{ t('subcontractorWork.quoteReady') }}
                  </p>

                  <p>
                    {{ t('subcontractorWork.quoteReadyHelp') }}
                  </p>

                  <dl class="details-list quote-details">
                    <div>
                      <dt>{{ t('subcontractorWork.quoteId') }}</dt>
                      <dd>
                        #{{ item.completedRecord.quoteOutcome.draftQuote.quoteId }}
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.quoteStatus') }}</dt>
                      <dd>{{ t('subcontractorWork.draft') }}</dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.materialAmount') }}</dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.materialAmount) }}
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.labourAmount') }}</dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.labourAmount) }}
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.labourHours') }}</dt>
                      <dd>
                        {{ formatNumber(item.completedRecord.quoteOutcome.draftQuote.labourHours) }}
                        {{ t('subcontractorWork.hours') }}
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.hourlyRate') }}</dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.hourlyRate) }}
                      </dd>
                    </div>

                    <div>
                      <dt>{{ t('subcontractorWork.subtotal') }}</dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.subtotal) }}
                      </dd>
                    </div>

                    <div>
                      <dt>
                        {{ t('quoteReview.gst') }} ({{ formatPercent(item.completedRecord.quoteOutcome.draftQuote.gstRate) }})
                      </dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.gstAmount) }}
                      </dd>
                    </div>

                    <div>
                      <dt>
                        {{ t('quoteReview.qst') }} ({{ formatPercent(item.completedRecord.quoteOutcome.draftQuote.qstRate) }})
                      </dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.qstAmount) }}
                      </dd>
                    </div>

                    <div class="quote-total">
                      <dt>{{ t('subcontractorWork.quoteTotal') }}</dt>
                      <dd>
                        {{ formatCurrency(item.completedRecord.quoteOutcome.draftQuote.totalAmount) }}
                      </dd>
                    </div>
                  </dl>

                  <p class="quote-not-sent">
                    {{ t('subcontractorWork.quoteNotSent') }}
                  </p>
                </QuoteReview>

                <p
                  v-else-if="
                    item.completedRecord.quoteOutcome.status === 'CALCULATION_FAILED'
                  "
                  class="owner-request-error"
                >
                  {{ t('subcontractorWork.quoteFailed') }}
                </p>

                <p v-else>
                  {{ t('subcontractorWork.quoteUnknown') }}
                </p>
              </div>
            </div>

            <RouterLink
              :to="{
                name: 'subcontractor-site-evaluation',
                params: { siteEvaluationId: item.id },
              }"
              class="owner-button owner-button--secondary work-open"
            >
              {{ t('subcontractorWork.viewCompleted') }}
            </RouterLink>
          </li>
        </ul>
      </section>
    </template>
  </div>
</template>

<style scoped>
.work-page,
.work-section,
.work-list {
  display: grid;
  gap: var(--space-16);
}

.work-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.work-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.work-list li {
  display: grid;
  gap: var(--space-12);
}

.work-open {
  justify-self: start;
}

.work-notification {
  display: grid;
  gap: var(--space-8);
  justify-items: start;
}

.completed-details,
.measurement-section,
.quote-section {
  display: grid;
  gap: var(--space-12);
}

.completed-details {
  padding: var(--space-16);
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius-md);
}

.completed-details h3,
.measurement-section h3,
.quote-section h3 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.details-list {
  display: grid;
  gap: var(--space-8);
  margin: 0;
}

.details-list > div {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: var(--space-8);
}

.details-list dt {
  font-weight: 600;
}

.details-list dd {
  margin: 0;
  overflow-wrap: anywhere;
}

.measurement-card {
  display: grid;
  gap: var(--space-8);
  padding: var(--space-12);
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius-md);
}

.measurement-card h4 {
  font-weight: 600;
}

.quote-section {
  padding-top: var(--space-12);
  border-top: 1px solid var(--border-subtle);
}

.quote-total {
  padding-top: var(--space-8);
  border-top: 1px solid var(--border-subtle);
  font-weight: 700;
}

.quote-status {
  font-weight: 600;
}

.quote-not-sent {
  font-weight: 600;
}

@media (max-width: 600px) {
  .details-list > div {
    grid-template-columns: 1fr;
    gap: var(--space-4);
  }
}
</style>
