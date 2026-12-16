<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import QuoteReview from '@/components/QuoteReview.vue'
import { getPublicJson } from '@/services/api'
import type { QuoteReviewData } from '@/types/subcontractorWork'
import { useI18n } from 'vue-i18n'
import { ApiError } from '@/services/quoteRequestService'
import { getTrackedRequest } from '@/services/trackingService'
import type { TrackedRequest } from '@/types/tracking'
import { site } from '@/content/landing'

// The token comes from the address /track/:token (see router/index.ts)
const props = defineProps<{ token: string }>()

const { t, locale } = useI18n()

// One state at a time: loading, then found, expired, invalid or error
type State = 'loading' | 'found' | 'expired' | 'invalid' | 'error'
const state = ref<State>('loading')
const request = ref<TrackedRequest | null>(null)

const quote = ref<QuoteReviewData>()
const quoteError = ref(false)

watch(() => props.token, async (token, _, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  state.value = 'loading'
  quote.value = undefined
  quoteError.value = false
  try {
    const tracked = await getTrackedRequest(token, locale.value)
    if (!current) return
    request.value = tracked
    state.value = 'found'
  } catch (error) {
    if (!current) return
    const kind = error instanceof ApiError ? error.kind : 'server'
    state.value = kind === 'expired' || kind === 'invalid' ? kind : 'error'
    return
  }
  if (request.value.status !== 'QUOTED') return
  try {
    const result = await getPublicJson<QuoteReviewData>(
      `/api/tracking/${encodeURIComponent(token)}/quote`, locale.value,
    )
    if (!current) return
    if (result.details.status === 'SENT') quote.value = result
    else quoteError.value = true
  } catch {
    if (current) quoteError.value = true
  }
}, { immediate: true })

// For example "4 décembre 2026" or "December 4, 2026"
const requestedOn = computed(() =>
  request.value
    ? new Intl.DateTimeFormat(locale.value, { dateStyle: 'long' }).format(new Date(request.value.requestedAt))
    : '',
)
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
            <strong class="status" data-test="tracking-status">{{ t(`tracking.statuses.${request.status}`) }}</strong>
          </dd>
        </div>
      </dl>
      <QuoteReview v-if="quote" :quote-id="quote.details.quoteId" :sent-quote="quote" />
      <p v-else-if="quoteError" role="alert">{{ t('quoteReview.error') }}</p>
      <p v-else-if="request.status === 'QUOTED'" role="status">{{ t('quoteReview.loading') }}</p>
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
}
</style>
