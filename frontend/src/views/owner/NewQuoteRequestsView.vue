<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import NewQuoteRequestList from '@/components/owner/NewQuoteRequestList.vue'

const { t } = useI18n()
</script>

<template>
  <main class="new-quote-requests-page">
    <h1>{{ t('ownerDashboard.title') }}</h1>

    <NewQuoteRequestList />
  </main>
</template>

<style scoped>
.new-quote-requests-page {
  width: 100%;
  max-width: 800px;
  margin-inline: auto;

  display: flex;
  flex-direction: column;
  gap: 32px;
}
</style>
