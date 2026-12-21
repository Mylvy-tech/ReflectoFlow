<script setup lang="ts">
import { inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import QuoteBreakdown from '@/components/QuoteBreakdown.vue'
import { requireAccountToken } from '@/services/api'
import { getProjectQuote } from '@/services/ownerProjectService'
import type { QuoteBreakdownData } from '@/types/quote'

const props = defineProps<{ projectId: string }>()
const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const quote = ref<QuoteBreakdownData>()
const failed = ref(false)

watch(() => props.projectId, async (projectId, _previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  quote.value = undefined
  failed.value = false
  try {
    const token = await requireAccountToken(session)
    const result = await getProjectQuote(projectId, token, locale.value)
    if (active) quote.value = result
  } catch {
    if (active) failed.value = true
  }
}, { immediate: true })
</script>

<template>
  <div class="owner-main projects-page">
    <header class="projects-heading">
      <p>{{ t('owner.projects.context') }}</p>
      <h1>
        {{ quote
          ? t('owner.projects.details.approvedQuote', { reference: quote.details.quoteId })
          : t('owner.projects.quoteView.title') }}
      </h1>
    </header>

    <div v-if="quote" class="project-quote-card">
      <QuoteBreakdown :quote="quote" class="project-quote-breakdown" />
    </div>
    <p v-else-if="failed" class="owner-request-error" role="alert">{{ t('owner.projects.quoteView.failed') }}</p>
    <p v-else role="status">{{ t('quoteReview.loading') }}</p>

    <RouterLink
      :to="{ name: 'owner-project-details', params: { projectId } }"
      class="owner-button owner-button--secondary project-action"
    >
      {{ t('owner.projects.quoteView.back') }}
    </RouterLink>
  </div>
</template>

<style scoped>
.project-quote-card {
  padding: var(--space-24);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-record);
  background: var(--color-surface);
}

.project-quote-breakdown {
  margin: 0;
}

.project-quote-breakdown > :deep(div) {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
}
</style>
