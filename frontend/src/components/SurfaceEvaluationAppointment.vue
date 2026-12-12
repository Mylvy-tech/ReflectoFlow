<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AssignedSiteEvaluation } from '@/types/surfaceEvaluation'

const props = defineProps<{ evaluation: AssignedSiteEvaluation }>()
const { t, locale } = useI18n()

const address = computed(() => {
  const { street, city, province, postalCode } = props.evaluation
  return t('surfaceEvaluation.address', { street, city, province, postalCode })
})
const date = computed(() => new Intl.DateTimeFormat(locale.value, { dateStyle: 'long' }))
const time = computed(() => new Intl.DateTimeFormat(locale.value === 'fr' ? 'fr-CA' : 'en-CA', {
  hour: 'numeric',
  minute: '2-digit',
}))
const start = computed(() => new Date(props.evaluation.startsAt))
const end = computed(() => new Date(props.evaluation.endsAt))
</script>

<template>
  <aside class="appointment" aria-labelledby="surface-evaluation-appointment">
    <h2 id="surface-evaluation-appointment">{{ t('surfaceEvaluation.appointment') }}</h2>
    <p class="request">{{ t('surfaceEvaluation.request', { id: evaluation.quoteRequestId }) }}</p>
    <div>
      <p>{{ evaluation.clientName }}</p>
      <p>{{ address }}</p>
    </div>
    <p class="date">
      {{ date.format(start) }} ·
      <time :datetime="evaluation.startsAt">{{ time.format(start) }}</time>
      –
      <time :datetime="evaluation.endsAt">{{ time.format(end) }}</time>
    </p>
  </aside>
</template>

<style scoped>
.appointment {
  display: grid;
  gap: var(--space-16);
  padding: var(--space-24);
  border-radius: var(--radius-control);
  background: var(--color-pale);
  overflow-wrap: anywhere;
}

.appointment h2 {
  padding-bottom: var(--space-16);
  border-bottom: 1px solid var(--color-gold);
  font-size: var(--font-size-h3);
  letter-spacing: -0.025em;
  line-height: 1.25;
}

.request {
  font-weight: 600;
}

.date {
  color: var(--color-text-muted);
  font-size: var(--font-size-small);
}

@media (max-width: 700px) {
  .appointment {
    padding: var(--space-16);
  }
}
</style>
