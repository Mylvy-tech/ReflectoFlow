<script setup lang="ts">
import { computed, inject, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import { getJson, postJson, requireAccountToken } from '@/services/api'
import type { QuoteReviewData as Review } from '@/types/subcontractorWork'

const props = defineProps<{ quoteId: number; client?: string; sentQuote?: Review }>()
const emit = defineEmits<{ sent: [quoteId: number] }>()
const session = inject(accountSessionKey, null)
const { t, te, locale } = useI18n()
const loaded = ref<Review>()
const review = computed(() => props.sentQuote ?? loaded.value)
const details = computed(() => review.value?.details)
const busy = ref(false)
const confirming = ref(false)
const error = ref('')
const language = computed(() => locale.value === 'fr' ? 'fr-CA' : 'en-CA')
const currency = computed(() => new Intl.NumberFormat(language.value, {
  style: 'currency', currency: 'CAD',
}))

async function request(send = false) {
  if (props.sentQuote) return
  if (busy.value || (send && (!confirming.value || details.value?.status !== 'DRAFT'))) return
  busy.value = true
  error.value = ''
  try {
    const token = await requireAccountToken(session)
    const path = '/api/quotes/' + props.quoteId
    const read = () => getJson<Review>(path, locale.value, token)
    let result: Review
    if (send) {
      try {
        result = await postJson<Review>(path + '/send', {}, locale.value, token)
      } catch {
        // A lost response can follow a successful send. Check without resending.
        const latest = await read()
        if (latest.details.quoteId === props.quoteId && latest.details.status === 'DRAFT') {
          loaded.value = latest
          error.value = 'quoteReview.stillDraft'
          return
        }
        result = { ...latest, alreadySent: true }
      }
    } else {
      result = await read()
    }
    if (result.details.quoteId !== props.quoteId ||
        (result.details.status !== 'SENT' && (send || result.details.status !== 'DRAFT'))) {
      throw new Error('Unexpected quote response')
    }
    loaded.value = result
    if (result.details.status === 'SENT') emit('sent', result.details.quoteId)
  } catch {
    loaded.value = undefined
    error.value = send ? 'quoteReview.failed' : 'quoteReview.error'
  } finally {
    confirming.value = false
    busy.value = false
  }
}
</script>

<template>
  <div class="review">
    <template v-if="!review || !details">
      <slot v-if="!error" />
      <p v-if="error" role="alert">{{ t(error) }}</p>
      <button class="owner-button" type="button" :disabled="busy" @click="request()">
        {{ t(busy ? 'quoteReview.loading' : 'quoteReview.open') }}
      </button>
    </template>
    <template v-else>
      <h3 role="status">{{ details.status === 'SENT'
        ? t(review.alreadySent ? 'quoteReview.alreadySent' : 'quoteReview.sent', { id: quoteId })
        : t('quoteReview.number', { id: quoteId }) }}</h3>
      <p v-if="review.expiresAt">{{ t('quoteReview.expires', {
        date: new Date(review.expiresAt).toLocaleString(language)
      }) }}</p>
      <dl>
        <div v-for="(line, index) in review.lines" :key="index">
          <dt>{{ te('surfaceEvaluation.films.' + line.filmType) ? t('surfaceEvaluation.films.' + line.filmType) : line.filmType }} · {{ line.areaSqm.toLocaleString(language, { maximumFractionDigits: 8 }) }} m² × {{ currency.format(line.pricePerSqm) }}/m²</dt>
          <dd>{{ currency.format(line.lineTotal) }}</dd>
        </div>
        <div><dt>{{ t('quoteReview.materials') }}</dt><dd>{{ currency.format(details.materialAmount) }}</dd></div>
        <div>
          <dt>{{ t('quoteReview.labour') }} · {{ details.labourHours.toLocaleString(language) }} h × {{ currency.format(details.hourlyRate) }}/h</dt>
          <dd>{{ currency.format(details.labourAmount) }}</dd>
        </div>
        <div><dt>{{ t('quoteReview.subtotal') }}</dt><dd>{{ currency.format(details.subtotal) }}</dd></div>
        <div><dt>{{ t('quoteReview.gst') }}</dt><dd>{{ currency.format(details.gstAmount) }}</dd></div>
        <div><dt>{{ t('quoteReview.qst') }}</dt><dd>{{ currency.format(details.qstAmount) }}</dd></div>
        <div><dt>{{ t('quoteReview.total') }}</dt><dd>{{ currency.format(details.totalAmount) }}</dd></div>
      </dl>
      <template v-if="!sentQuote && details.status === 'DRAFT'">
        <p v-if="error && !confirming" role="alert">{{ t(error) }}</p>
        <button v-if="!confirming" type="button" class="owner-button" @click="confirming = true">
          {{ t('quoteReview.send') }}
        </button>
        <template v-else>
          <p role="status">{{ t('quoteReview.confirm', {
            id: quoteId, total: currency.format(details.totalAmount), client: client || t('quoteReview.client')
          }) }}</p>
          <div class="actions">
            <button type="button" class="owner-button owner-button--secondary" :disabled="busy" @click="confirming = false">
              {{ t('quoteReview.cancel') }}
            </button>
            <button type="button" class="owner-button" :disabled="busy" @click="request(true)">
              {{ t(busy ? 'quoteReview.sending' : 'quoteReview.yes') }}
            </button>
          </div>
        </template>
      </template>
    </template>
  </div>
</template>

<style scoped>
.review { display: grid; gap: 1rem; }
.review > button { justify-self: start; }
.actions, dl > div { display: flex; flex-wrap: wrap; gap: .75rem; }
dl > div { justify-content: space-between; padding: .65rem 0; border-bottom: 1px solid #d6dfdf; }
dd { margin: 0; font-variant-numeric: tabular-nums; }
dl > div:last-child { font-weight: 700; font-size: 1.1rem; }
</style>
