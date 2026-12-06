<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <main class="owner-main owner-dashboard">
    <h1>{{ t('owner.workspace') }}</h1>

    <section class="owner-card incoming">
      <div>
        <h2>{{ t('owner.incoming') }}</h2>
        <p>{{ t('owner.incomingHelp') }}</p>
      </div>
      <button class="owner-button review-requests" disabled type="button">
        {{ t('owner.reviewRequests') }}
      </button>
    </section>

    <section class="owner-card subcontractors">
      <h2>{{ t('owner.subcontractors') }}</h2>
      <RouterLink :to="{ name: 'owner-add-subcontractor' }" class="owner-button">
        {{ t('owner.add.title') }}
      </RouterLink>
    </section>

    <section class="other-tools">
      <h2>{{ t('owner.otherTools') }}</h2>
      <div>
        <button type="button" disabled>{{ t('owner.pricing') }} →</button>
        <button type="button" disabled>{{ t('owner.reports') }} →</button>
      </div>
    </section>
  </main>
</template>

<style scoped>
.owner-dashboard {
  gap: var(--space-32);
  padding-block: var(--owner-gutter);
}

.owner-dashboard h2 {
  font-size: 20px;
  line-height: 1.25;
  letter-spacing: normal;
}

.incoming {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-24);
  min-height: 200px;
  border-color: var(--color-border);
}

.incoming p {
  margin-top: var(--space-8);
  color: var(--color-text-muted);
}

.review-requests {
  width: min(380px, 100%);
}

.subcontractors,
.other-tools {
  display: grid;
  gap: var(--space-16);
}

.other-tools {
  min-height: 195px;
  align-content: space-between;
  padding: var(--space-24);
  border-radius: var(--radius-control);
  background: var(--color-background-mute);
}

.other-tools button {
  margin-right: var(--space-8);
  padding-inline: var(--space-12);
  background: var(--color-surface);
}

@media (max-width: 700px) {
  .owner-dashboard {
    gap: var(--space-24);
  }

  .incoming {
    align-items: flex-start;
    flex-direction: column;
    justify-content: space-between;
    min-height: 247px;
  }

  .other-tools {
    min-height: 220px;
  }
}
</style>
