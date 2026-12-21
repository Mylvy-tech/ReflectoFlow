<script setup lang="ts">
withDefaults(defineProps<{
  title: string
  status: string
  heading?: 'h2' | 'h3'
  headingId?: string
}>(), { heading: 'h3' })
</script>

<template>
  <article class="record-row" :aria-labelledby="headingId">
    <component :is="heading" :id="headingId" class="record-title">{{ title }}</component>
    <div class="record-details">
      <slot />
    </div>
    <p class="record-status">{{ status }}</p>
    <slot name="actions" />
  </article>
</template>

<style scoped>
.record-row {
  display: flex;
  flex-direction: column;
  gap: 8px;

  padding: 24px;

  border: 1px solid var(--color-border);
  border-radius: var(--radius-record);

  background: var(--color-surface);
  overflow-wrap: anywhere;
}

.record-title {
  letter-spacing: -0.005em;
}

.record-details {
  color: var(--color-text-muted);
}

.record-status {
  color: var(--color-heading);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: 0.0125em;
}
</style>
