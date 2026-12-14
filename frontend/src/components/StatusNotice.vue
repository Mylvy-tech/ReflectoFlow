<script setup lang="ts">
withDefaults(
  defineProps<{
    title: string
    message?: string
    tone?: 'info' | 'error' | 'warning'
  }>(),
  { message: '', tone: 'info' },
)
</script>

<template>
  <div
    class="notice"
    :class="`notice-${tone}`"
    :role="tone === 'info' ? 'status' : 'alert'"
  >
    <p class="notice-title">{{ title }}</p>
    <p v-if="message" class="notice-message">{{ message }}</p>
    <div v-if="$slots.default" class="notice-actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.notice {
  display: flex;
  flex-direction: column;
  gap: 8px;

  padding: 16px;

  border: 1px solid transparent;
  border-radius: var(--radius-control);

  overflow-wrap: anywhere;
}

.notice-info {
  background: var(--color-background-mute);
}

.notice-error {
  border-color: var(--color-error);
  background: var(--color-error-background);
}

.notice-warning {
  background: var(--color-warning-background);
}

.notice-warning :is(.notice-title, .notice-message) {
  color: var(--color-warning);
}

.notice-title {
  color: var(--color-heading);
  font-weight: 600;
}

.notice-error .notice-title {
  color: var(--color-error);
}

.notice-message {
  color: var(--color-text-muted);
}

.notice-actions {
  margin-top: 8px;
}

@media (max-width: 600px) {
  .notice-actions :deep(button) {
    width: 100%;
  }
}
</style>
