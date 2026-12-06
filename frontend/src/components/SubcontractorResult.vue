<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { SavedSubcontractor } from '@/types/subcontractor'

const props = defineProps<{ record: SavedSubcontractor }>()
defineEmits<{ addAnother: [] }>()
const { t } = useI18n()

const sent = computed(() => props.record.invitationStatus === 'SENT')
const phone = computed(() => props.record.phone.replace(/^(\d{3})(\d{3})(\d{4})$/, '$1 $2-$3'))
</script>

<template>
  <div class="subcontractor-result">
    <section class="owner-card saved-contact" :aria-label="t('owner.add.savedContact')">
      <p class="active-status">{{ t('owner.add.active') }}</p>
      <div class="contact-details">
        <h2>{{ record.fullName }}</h2>
        <p>{{ record.email }}</p>
        <p>{{ phone }}</p>
      </div>
    </section>

    <section class="invitation-notice" :class="{ 'invitation-failed': !sent }" aria-labelledby="invitation-status">
      <h2 id="invitation-status">
        {{ t(sent ? 'owner.add.invitationSent' : 'owner.add.invitationFailed') }}
      </h2>
      <p>{{ t(sent ? 'owner.add.invitationSentDetail' : 'owner.add.invitationFailedDetail') }}</p>
    </section>

    <div class="result-actions">
      <button v-if="sent" type="button" class="owner-button" @click="$emit('addAnother')">
        {{ t('owner.add.addAnother') }}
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
.invitation-notice,
.result-actions {
  display: grid;
}

.saved-contact {
  gap: var(--space-12);
}

.active-status {
  width: min(184px, 100%);
  padding: var(--space-4) var(--space-12);
  border-radius: var(--radius-pill);
  background: var(--color-success-background);
  color: var(--color-success);
  font-size: 14px;
  font-weight: 600;
}

.contact-details {
  gap: var(--space-4);
  color: var(--color-text-muted);
}

.contact-details h2 {
  font-size: 20px;
  line-height: 1.25;
  letter-spacing: normal;
}

.invitation-notice {
  gap: var(--space-8);
  padding: var(--space-16);
  border-radius: var(--radius-control);
  background: var(--color-success-background);
}

.invitation-notice h2 {
  padding: var(--space-4) var(--space-12);
  color: var(--color-success);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: normal;
}

.invitation-failed {
  background: var(--color-warning-background);
}

.invitation-failed h2 {
  color: var(--color-warning);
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
