<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

const props = defineProps<{ siteEvaluationId: number }>()
const router = useRouter()
const store = useSiteEvaluationStore()
const { t, d } = useI18n()

const { evaluation: work, loading, loadError, unavailable, noLongerAssigned } = useAssignedSiteEvaluation(
  () => props.siteEvaluationId,
  { showCompleted: true },
)
const canRecord = computed(() => work.value?.id === props.siteEvaluationId && work.value.status === 'IN_PROGRESS')
const phone = computed(() => work.value?.clientPhone.replace(/^(\d{3})(\d{3})(\d{4})$/, '$1 $2-$3'))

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

    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" data-test="detail-loading" />

    <StatusNotice
      v-else-if="unavailable"
      :title="t(noLongerAssigned ? 'surfaceEvaluation.workDetails.notAssigned' : 'surfaceEvaluation.unavailable.warning')"
      tone="error"
      data-test="detail-load-error"
    />
    <StatusNotice v-else-if="loadError" tone="error" :title="t(loadError)" data-test="detail-load-error" />

    <template v-else-if="work">
      <div class="owner-page-heading">
        <p>{{ t('surfaceEvaluation.workDetails.context', { id: work.quoteRequestId, client: work.clientName, city: work.city }) }}</p>
      </div>
      <p class="instructions">{{ t('surfaceEvaluation.workDetails.intro') }}</p>

      <article class="owner-card visit-summary" data-test="detail-card">
        <h2>{{ t('surfaceEvaluation.workDetails.evaluation', { id: work.quoteRequestId }) }}</h2>
        <div>
          <p>{{ t(canRecord ? 'surfaceEvaluation.workDetails.pending' : 'surfaceEvaluation.workDetails.completed') }} · {{ t('surfaceEvaluation.workDetails.at', { client: work.clientName }) }}</p>
          <p><time :datetime="work.startsAt">{{ d(new Date(work.startsAt), 'submittedAt') }}</time></p>
          <p>
            {{ t('surfaceEvaluation.address', { street: work.street, city: work.city, province: work.province, postalCode: work.postalCode }) }} ·
            <a :href="`tel:${work.clientPhone}`" data-test="detail-phone">{{ phone }}</a>
          </p>
        </div>
      </article>

      <section v-if="canRecord" class="visit" aria-labelledby="visit-title">
        <h2 id="visit-title">{{ t('surfaceEvaluation.workDetails.visitTitle') }}</h2>
        <p>{{ t('surfaceEvaluation.workDetails.visitHelp') }}</p>
        <button type="button" class="owner-button" @click="recordEvaluation">{{ t('surfaceEvaluation.workDetails.record') }}</button>
      </section>
    </template>

    <RouterLink :to="{ name: 'subcontractor-work' }" class="owner-button owner-button--secondary back" data-test="detail-back">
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
}
</style>
