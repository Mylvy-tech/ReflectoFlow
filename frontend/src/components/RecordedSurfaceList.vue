<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { SurfaceInput } from '@/types/surfaceEvaluation'

defineProps<{ surfaces: SurfaceInput[] }>()
const { t, n } = useI18n()

function formatNumber(value: number) {
  return n(value, { maximumSignificantDigits: 21 })
}
</script>

<template>
  <ol class="recorded-surfaces" role="list">
    <li v-for="(surface, index) in surfaces" :key="index" class="recorded-surface">
      <h3>{{ t('surfaceEvaluation.rowTitle', { row: index + 1 }) }}</h3>
      <p v-if="surface.location" class="surface-location">{{ surface.location }}</p>
      <p>
        {{ formatNumber(surface.width) }} {{ surface.lengthUnit }} ×
        {{ formatNumber(surface.height) }} {{ surface.lengthUnit }} · {{ formatNumber(surface.quantity) }}<template v-if="surface.surfaceType"> · {{ surface.surfaceType }}</template>
      </p>
      <p>{{ t(`surfaceEvaluation.films.${surface.recommendedFilm}`) }}</p>
      <p v-if="surface.materialAmount !== null" class="material">
        {{ t('surfaceEvaluation.material', { amount: formatNumber(surface.materialAmount), unit: surface.materialUnit }) }}
      </p>
      <slot name="row-actions" :surface="surface" :index="index" />
    </li>
  </ol>
</template>

<style scoped>
.recorded-surfaces,
.recorded-surface {
  display: grid;
}

.recorded-surfaces {
  gap: var(--space-16);
  list-style: none;
  margin: 0;
  padding: 0;
}

.recorded-surface {
  gap: var(--space-8);
}

.recorded-surface + .recorded-surface {
  padding-top: var(--space-16);
  border-top: 1px solid var(--color-border);
}

.recorded-surface p {
  color: var(--color-text-muted);
}

.recorded-surface .surface-location {
  color: var(--color-heading);
  font-weight: 600;
}

.material {
  font-size: var(--font-size-small);
}
</style>
