<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import QuoteReview from '@/components/QuoteReview.vue'
import type { QuoteOutcome } from '@/types/subcontractorWork'

defineProps<{ quote: NonNullable<QuoteOutcome['sentQuote']> }>()
const { t, locale } = useI18n()
</script>

<template>
  <QuoteReview :key="quote.quoteId" :quote-id="quote.quoteId">
    <h3 role="status">{{ t('quoteReview.sent', { id: quote.quoteId }) }}</h3>
    <p>{{ t('quoteReview.expires', { date: new Date(quote.expiresAt).toLocaleString(locale) }) }}</p>
  </QuoteReview>
</template>
