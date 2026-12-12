<script setup lang="ts">
import { computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import EvaluationDecision from '@/components/EvaluationDecision.vue'
import RecordedSurfaceList from '@/components/RecordedSurfaceList.vue'
import SiteEvaluationStep from '@/components/SiteEvaluationStep.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationExit } from '@/composables/useSiteEvaluationExit'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'

const props = defineProps<{ siteEvaluationId: number }>()
const { t } = useI18n()
const router = useRouter()
const store = useSiteEvaluationStore()
const { evaluation, loading, loadError, unavailable } = useAssignedSiteEvaluation(() => props.siteEvaluationId)
const { pendingExit, exitEvaluation, keepWorking, discardAndExit } = useSiteEvaluationExit(
  () => props.siteEvaluationId,
  { isUnavailable: () => unavailable.value },
)
const surfacesRoute = computed(() => ({
  name: 'subcontractor-surface-evaluation',
  params: { siteEvaluationId: props.siteEvaluationId },
}))
const hasDraft = computed(() =>
  store.siteEvaluationId === props.siteEvaluationId && store.windowMeasurements.length > 0,
)

function open() {
  if (!hasDraft.value) void router.replace(surfacesRoute.value)
}

watch(evaluation, (assigned) => {
  if (assigned) open()
})
</script>

<template>
  <EvaluationDecision v-if="unavailable" kind="unavailable" />
  <EvaluationDecision v-else-if="pendingExit" kind="exit" @keep-working="keepWorking" @discard="discardAndExit" />
  <div v-show="!unavailable && !pendingExit" class="owner-main installation-details">
    <header>
      <h1>{{ t('surfaceEvaluation.title') }}</h1>
      <p>{{ t('surfaceEvaluation.installation.intro') }}</p>
    </header>
    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" />
    <StatusNotice v-else-if="loadError" :title="t(loadError)" tone="error">
      <RouterLink class="owner-button owner-button--secondary" :to="{ name: 'subcontractor-work' }">
        {{ t('surfaceEvaluation.backToWork') }}
      </RouterLink>
    </StatusNotice>
    <SiteEvaluationStep v-else-if="evaluation && hasDraft" :evaluation="evaluation" :step="t('surfaceEvaluation.installation.step')">
      <section class="owner-card installation-card" aria-labelledby="installation-details-title">
        <h2 id="installation-details-title">{{ t('surfaceEvaluation.installation.title') }}</h2>
        <RecordedSurfaceList :surfaces="store.windowMeasurements" />
        <div class="installation-actions">
          <RouterLink class="owner-button owner-button--secondary" :to="surfacesRoute">
            {{ t('surfaceEvaluation.back') }}
          </RouterLink>
          <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">
            {{ t('surfaceEvaluation.exit') }}
          </button>
        </div>
      </section>
    </SiteEvaluationStep>
  </div>
</template>

<style scoped>
.installation-details {
  overflow-wrap: anywhere;
}

header,
.installation-card {
  display: grid;
}

header {
  gap: var(--space-8);
}

header p {
  color: var(--color-text-muted);
}

.installation-card {
  gap: var(--space-16);
  border-color: var(--color-border);
}

.installation-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-12);
}

.installation-actions .owner-button {
  width: min(220px, 100%);
}

@media (max-width: 700px) {
  .installation-details {
    gap: var(--space-24);
  }

  .installation-card {
    padding: var(--space-16);
  }

  .installation-actions .owner-button {
    width: 100%;
  }
}
</style>
