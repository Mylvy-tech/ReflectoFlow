<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import EvaluationDecision from '@/components/EvaluationDecision.vue'
import SurfaceEvaluationAppointment from '@/components/SurfaceEvaluationAppointment.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

const props = defineProps<{ siteEvaluationId: number }>()
const router = useRouter()
const store = useSiteEvaluationStore()
const { t } = useI18n()
const { evaluation, loading, loadError, unavailable } = useAssignedSiteEvaluation(
  () => props.siteEvaluationId,
  { showCompleted: true },
)
const canRecord = computed(() => evaluation.value?.status === 'IN_PROGRESS')
const phone = computed(() => evaluation.value?.clientPhone.replace(/^(\d{3})(\d{3})(\d{4})$/, '$1 $2-$3'))

function recordEvaluation() {
  if (!canRecord.value) return
  const siteEvaluationId = props.siteEvaluationId
  store.start(siteEvaluationId)
  void router.push({ name: 'subcontractor-surface-evaluation', params: { siteEvaluationId } })
}
</script>

<template>
  <EvaluationDecision v-if="unavailable" kind="unavailable" />
  <div v-else class="owner-main detail-page">
    <h1>{{ t('surfaceEvaluation.workDetails.title') }}</h1>
    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" />
    <StatusNotice v-else-if="loadError" :title="t(loadError)" tone="error" />
    <template v-else-if="evaluation">
      <div class="visit-details">
        <SurfaceEvaluationAppointment :evaluation="evaluation" />
        <a :href="`tel:${evaluation.clientPhone}`">{{ phone }}</a>
      </div>
      <section v-if="canRecord" class="owner-card visit-details" aria-labelledby="record-visit-title">
        <h2 id="record-visit-title">{{ t('surfaceEvaluation.workDetails.visitTitle') }}</h2>
        <p>{{ t('surfaceEvaluation.workDetails.visitHelp') }}</p>
        <button class="owner-button" type="button" @click="recordEvaluation">
          {{ t('surfaceEvaluation.workDetails.record') }}
        </button>
      </section>
      <p v-else>{{ t('surfaceEvaluation.workDetails.completed') }}</p>
    </template>
    <RouterLink class="owner-button owner-button--secondary back" :to="{ name: 'subcontractor-work' }">
      {{ t('surfaceEvaluation.backToWork') }}
    </RouterLink>
  </div>
</template>

<style scoped>
.detail-page {
  overflow-wrap: anywhere;
}

.visit-details {
  display: grid;
  gap: var(--space-16);
}

.visit-details .owner-button,
.back {
  width: min(320px, 100%);
}
</style>
