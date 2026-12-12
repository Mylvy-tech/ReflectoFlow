<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { SavedSubcontractor } from '@/types/subcontractor'
import { formatPhone } from '@/utils/formatPhone'

const props = defineProps<{
  record: SavedSubcontractor
  retrying: boolean
  retryFailed: boolean
}>()
defineEmits<{ retry: [] }>()
const { t } = useI18n()

const sent = computed(() => props.record.invitationStatus === 'SENT')
const phone = computed(() => formatPhone(props.record.phone))
</script>

<template>
  <div class="subcontractor-result">
    <section class="owner-card saved-contact" :aria-label="t('owner.add.savedContact')">
      <p class="owner-badge">{{ t('owner.add.active') }}</p>
      <div class="contact-details">
        <h2>{{ record.fullName }}</h2>
        <p>{{ record.email }}</p>
        <p>{{ phone }}</p>
      </div>
    </section>

    <section
      class="owner-notice"
      :class="{ 'owner-notice--warning': !sent }"
      aria-labelledby="invitation-status"
      aria-live="polite"
    >
      <h2 id="invitation-status" class="owner-badge" :class="{ 'owner-badge--warning': !sent }">
        {{ t(sent ? 'owner.add.invitationSent' : 'owner.add.invitationFailed') }}
      </h2>
      <p>{{ t(sent ? 'owner.add.invitationSentDetail' : 'owner.add.invitationFailedDetail') }}</p>
    </section>

    <div class="result-actions">
      <p v-if="retryFailed" class="owner-request-error" role="alert">
        {{ t('owner.add.retryError') }}
      </p>
      <RouterLink v-if="sent" :to="{ name: 'owner-add-subcontractor' }" class="owner-button">
        {{ t('owner.add.addAnother') }}
      </RouterLink>
      <button
        v-else
        type="button"
        class="owner-button"
        :aria-disabled="retrying"
        :aria-busy="retrying"
        @click="$emit('retry')"
      >
        {{ t(retrying ? 'owner.add.retrying' : 'owner.add.retry') }}
      </button>
      <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-button owner-button--secondary">
        {{ t('owner.add.back') }}
      </RouterLink>
    </div>
  </div>
</template>

<style scoped>
.subcontractor-result {
  display: grid;
  gap: var(--space-16);
  width: min(600px, 100%);
  overflow-wrap: anywhere;
}

.saved-contact,
.contact-details,
.result-actions {
  display: grid;
}

.saved-contact {
  gap: var(--space-12);
}

.contact-details {
  gap: var(--space-4);
  color: var(--color-text-muted);
}

.contact-details h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
  letter-spacing: normal;
}

.result-actions {
  gap: var(--space-8);
}

.result-actions .owner-button {
  padding-block: 0;
}

@media (max-width: 700px) {
  .saved-contact {
    padding: var(--space-16);
  }
}
</style>
