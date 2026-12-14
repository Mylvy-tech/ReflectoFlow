<script setup lang="ts">
withDefaults(defineProps<{
  id: string
  label: string
  required?: boolean
  hint?: string
  error?: string
  announceError?: boolean
}>(), { announceError: true })
</script>

<template>
  <div class="field" :class="{ 'has-error': !!error }">
    <label :for="id">
      {{ label }}
      <span v-if="required" class="required-marker" aria-hidden="true">
        *
      </span>
    </label>

    <slot />

    <small v-if="hint" :id="`${id}-hint`" class="hint">
      {{ hint }}
    </small>

    <p v-if="error" :id="`${id}-error`" class="error" :role="announceError ? 'alert' : undefined">
      {{ error }}
    </p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 8px;
}

label {
  color: var(--color-heading);
  font-size: var(--font-size-label);
  font-weight: 600;
  line-height: 1.4;
}

.required-marker {
  margin-left: 2px;
  color: var(--color-error);
}

.hint,
.error {
  margin: 0;
  font-size: var(--font-size-small);
  font-weight: 400;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.hint {
  color: var(--color-text-muted);
}

.error {
  color: var(--color-error);
}

.has-error :deep(input),
.has-error :deep(select),
.has-error :deep(textarea) {
  border-color: var(--color-error);
}
</style>
