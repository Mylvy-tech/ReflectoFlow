<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import NewQuoteRequestList from '@/components/owner/NewQuoteRequestList.vue'

const { t } = useI18n()
</script>

<template>
  <div class="owner-main">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }}</p>
      <h1>{{ t('owner.incoming') }}</h1>
    </div>

    <RouterLink
      :to="{ name: 'owner-scheduled-evaluations' }"
      class="owner-button owner-button--secondary scheduled-link"
    >
      {{ t('owner.scheduledEvaluations.open') }}
    </RouterLink>

    <NewQuoteRequestList />
  </div>
</template>

<style scoped>
.scheduled-link {
  align-self: flex-start;
}
</style>
