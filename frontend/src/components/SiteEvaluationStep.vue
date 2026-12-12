<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SurfaceEvaluationAppointment from '@/components/SurfaceEvaluationAppointment.vue'
import type { AssignedSiteEvaluation } from '@/types/surfaceEvaluation'

defineProps<{ evaluation: AssignedSiteEvaluation; step?: string }>()
const { t } = useI18n()
</script>

<template>
  <div class="evaluation-layout">
    <div class="evaluation-task">
      <div v-if="step" class="evaluation-steps">
        <p aria-current="step">{{ step }}</p>
        <p>{{ t('surfaceEvaluation.steps') }}</p>
      </div>
      <slot />
    </div>
    <SurfaceEvaluationAppointment :evaluation="evaluation" />
  </div>
</template>

<style scoped>
.evaluation-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(220px, 25%);
  align-items: start;
  gap: var(--space-32);
}

.evaluation-task,
.evaluation-steps {
  display: grid;
}

.evaluation-task {
  gap: var(--space-16);
}

.evaluation-steps {
  gap: var(--space-8);
  padding: var(--space-16);
  background: var(--color-pale);
}

.evaluation-steps p:first-child {
  font-weight: 600;
}

.evaluation-steps p + p {
  color: var(--color-text-muted);
  font-size: var(--font-size-small);
}

@media (max-width: 900px) {
  .evaluation-layout {
    grid-template-columns: minmax(0, 1fr);
    gap: var(--space-24);
  }
}
</style>
