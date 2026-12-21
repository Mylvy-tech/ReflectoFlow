<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { QuoteBreakdownData } from '@/types/subcontractorWork'

defineProps<{ quote: QuoteBreakdownData }>()

const { t, te, locale } = useI18n()
const language = computed(() => locale.value === 'fr' ? 'fr-CA' : 'en-CA')
const currency = computed(() => new Intl.NumberFormat(language.value, {
  style: 'currency', currency: 'CAD',
}))
</script>

<template>
  <dl>
    <div v-for="(line, index) in quote.lines" :key="index">
      <dt>
        {{ te('surfaceEvaluation.films.' + line.filmType) ? t('surfaceEvaluation.films.' + line.filmType) : line.filmType }}
        · {{ line.areaSqm.toLocaleString(language, { maximumFractionDigits: 8 }) }} m² × {{ currency.format(line.pricePerSqm) }}/m²
      </dt>
      <dd>{{ currency.format(line.lineTotal) }}</dd>
    </div>
    <div><dt>{{ t('quoteReview.materials') }}</dt><dd>{{ currency.format(quote.details.materialAmount) }}</dd></div>
    <div>
      <dt>{{ t('quoteReview.labour') }} · {{ quote.details.labourHours.toLocaleString(language) }} h × {{ currency.format(quote.details.hourlyRate) }}/h</dt>
      <dd>{{ currency.format(quote.details.labourAmount) }}</dd>
    </div>
    <div><dt>{{ t('quoteReview.subtotal') }}</dt><dd>{{ currency.format(quote.details.subtotal) }}</dd></div>
    <div><dt>{{ t('quoteReview.gst') }}</dt><dd>{{ currency.format(quote.details.gstAmount) }}</dd></div>
    <div><dt>{{ t('quoteReview.qst') }}</dt><dd>{{ currency.format(quote.details.qstAmount) }}</dd></div>
    <div><dt>{{ t('quoteReview.total') }}</dt><dd>{{ currency.format(quote.details.totalAmount) }}</dd></div>
  </dl>
</template>

<style scoped>
dl > div {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: .75rem;
  padding: .65rem 0;
  border-bottom: 1px solid var(--color-border);
}
dd { margin: 0; font-variant-numeric: tabular-nums; }
dl > div:last-child { font-weight: 700; font-size: 1.1rem; }
</style>
