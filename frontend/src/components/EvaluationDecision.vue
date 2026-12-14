<script setup lang="ts">
import { computed, onMounted, useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import StatusNotice from '@/components/StatusNotice.vue'

const props = defineProps<{ kind: 'exit' | 'unavailable' }>()
defineEmits<{ keepWorking: []; discard: [] }>()
const { t } = useI18n()
const heading = useTemplateRef<HTMLHeadingElement>('heading')
const messages = computed(() => props.kind === 'exit' ? 'surfaceEvaluation.confirmExit' : 'surfaceEvaluation.unavailable')

onMounted(() => heading.value?.focus())
</script>

<template>
  <div class="owner-main evaluation-decision">
    <header>
      <h1 ref="heading" tabindex="-1">{{ t(`${messages}.title`) }}</h1>
      <p>{{ t(`${messages}.intro`) }}</p>
    </header>
    <div class="owner-card decision-card">
      <template v-if="kind === 'unavailable'">
        <StatusNotice
          class="evaluation-access-notice"
          tone="warning"
          :title="t('surfaceEvaluation.unavailable.warning')"
          :message="t('surfaceEvaluation.unavailable.help')"
        />
        <RouterLink class="owner-button" :to="{ name: 'subcontractor-work' }">
          {{ t('surfaceEvaluation.backToWork') }}
        </RouterLink>
      </template>
      <template v-else>
        <p>{{ t('surfaceEvaluation.confirmExit.prompt') }}</p>
        <div class="decision-actions">
          <button class="owner-button" type="button" @click="$emit('keepWorking')">
            {{ t('surfaceEvaluation.confirmExit.keepWorking') }}
          </button>
          <button class="owner-button owner-button--secondary" type="button" @click="$emit('discard')">
            {{ t('surfaceEvaluation.confirmExit.discard') }}
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
header,
.decision-card {
  display: grid;
}

.evaluation-decision {
  align-content: start;
  gap: var(--space-24);
  min-height: calc(100svh - 96px);
  overflow-wrap: anywhere;
}

header {
  gap: var(--space-8);
}

header p {
  color: var(--color-text-muted);
}

.decision-card {
  gap: var(--space-16);
  width: calc(75% - var(--space-32));
  border-color: var(--color-border);
}

.decision-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-12);
}

.owner-button {
  width: min(300px, 100%);
}

.evaluation-access-notice {
  padding: var(--space-24);
  border: 0;
}

@media (max-width: 900px) {
  .evaluation-decision {
    min-height: calc(100svh - 144px);
  }

  .decision-card {
    width: 100%;
  }
}

@media (max-width: 700px) {
  .decision-card,
  .evaluation-access-notice {
    padding: var(--space-16);
  }

  .owner-button {
    width: 100%;
  }
}
</style>
