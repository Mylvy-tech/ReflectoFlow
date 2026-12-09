<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <main class="forbidden-container">
    <h1>403</h1>
    <h2>{{ t('errors.forbidden.title') }}</h2>
    <p>{{ t('errors.forbidden.message') }}</p>
  </main>
</template>

<style scoped>
.forbidden-container {
  text-align: center;
  padding: 60px 20px;
}

h1 {
  font-size: 72px;
  color: var(--color-primary);
  margin-bottom: 16px;
}

h2 {
  color: var(--color-heading);
  margin-bottom: 12px;
}

p {
  color: var(--color-text-muted);
}
</style>