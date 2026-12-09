<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import NewQuoteRequestList from '@/components/owner/NewQuoteRequestList.vue'

const { t } = useI18n()
</script>

<template>
  <div class="owner-main new-quote-requests-page">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }}</p>
      <h1>{{ t('owner.incoming') }}</h1>
    </div>

    <NewQuoteRequestList />
  </div>
</template>

<style scoped>
.new-quote-requests-page > * {
  width: min(800px, 100%);
}
</style>
