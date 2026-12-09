<script setup lang="ts">
defineProps<{
  title: string
  status: string
}>()
</script>

<template>
  <article class="record-row">
    <h3 class="record-title">{{ title }}</h3>
    <div class="record-details">
      <slot />
    </div>
    <p class="record-status">{{ status }}</p>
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
