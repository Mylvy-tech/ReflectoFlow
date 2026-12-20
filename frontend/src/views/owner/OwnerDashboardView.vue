<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import { requireAccountToken } from '@/services/api'
import { listInvitationsToRetry } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'

const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const quoteRequestsRoute = { name: 'owner-new-quote-requests' }
const canReviewRequests = useRouter().hasRoute(quoteRequestsRoute.name)
const invitationsToRetry = ref<SavedSubcontractor[]>([])
const invitationListFailed = ref(false)

onMounted(async () => {
  try {
    const token = await requireAccountToken(session)
    invitationsToRetry.value = await listInvitationsToRetry(token, locale.value)
  } catch {
    invitationListFailed.value = true
  }
})
</script>

<template>
  <div class="owner-main owner-dashboard">
    <h1>{{ t('owner.workspace') }}</h1>

    <section class="owner-card incoming">
      <div class="incoming-summary">
        <p id="incoming-review-availability" class="incoming-availability">
          {{ t(canReviewRequests ? 'owner.requestsToReview' : 'owner.requestsUnavailable') }}
        </p>
        <h2>{{ t('owner.incoming') }}</h2>
        <p class="incoming-help">{{ t('owner.incomingHelp') }}</p>
      </div>
      <RouterLink v-if="canReviewRequests" :to="quoteRequestsRoute" class="owner-button review-requests">
        {{ t('owner.reviewRequests') }}
      </RouterLink>
      <button
        v-else
        class="owner-button review-requests"
        type="button"
        aria-describedby="incoming-review-availability"
        disabled
      >
        {{ t('owner.reviewRequests') }}
      </button>
    </section>

    <section class="owner-card projects" aria-labelledby="owner-projects-heading">
      <h2 id="owner-projects-heading">{{ t('owner.projects.title') }}</h2>
      <RouterLink :to="{ name: 'owner-projects' }" class="owner-button">
        {{ t('owner.projects.view') }}
      </RouterLink>
    </section>

    <section class="owner-card subcontractors">
      <h2>{{ t('owner.subcontractors') }}</h2>
      <RouterLink :to="{ name: 'owner-add-subcontractor' }" class="owner-button">
        {{ t('owner.add.title') }}
      </RouterLink>
      <div
        v-for="record in invitationsToRetry"
        :key="record.id"
        class="owner-notice owner-notice--warning"
      >
        <p :id="'subcontractor-name-' + record.id">{{ record.fullName }}</p>
        <p class="owner-badge owner-badge--warning">{{ t('owner.add.invitationFailed') }}</p>
        <RouterLink
          :to="{ name: 'owner-subcontractor-record', params: { id: record.id } }"
          class="owner-button owner-button--secondary"
          :aria-describedby="'subcontractor-name-' + record.id"
        >
          {{ t('owner.viewSubcontractor') }}
        </RouterLink>
      </div>
      <p v-if="invitationListFailed" class="owner-request-error" role="alert">
        {{ t('owner.invitationListError') }}
      </p>
    </section>

    <section class="other-tools">
      <h2>{{ t('owner.otherTools') }}</h2>
      <div>
        <button type="button" disabled>{{ t('owner.pricing') }} →</button>
        <button type="button" disabled>{{ t('owner.reports') }} →</button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.owner-dashboard {
  gap: var(--space-32);
  padding-block: var(--owner-gutter);
}

.owner-dashboard h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
  letter-spacing: -0.1px;
}

.incoming {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  min-height: 200px;
  border-color: var(--color-border);
}

.incoming-summary {
  display: grid;
  flex: 1;
  gap: 10px;
  min-width: 0;
}

.incoming-summary::before {
  content: '';
  width: 96px;
  height: 1px;
  background: var(--color-gold);
}

.incoming-availability {
  width: min(184px, 100%);
  padding: var(--space-4) var(--space-12);
  border-radius: var(--radius-pill);
  background: var(--color-background-mute);
  font-size: var(--font-size-label);
  font-weight: 600;
  line-height: 1.4;
}

.incoming-help {
  color: var(--color-text-muted);
}

.review-requests {
  flex-shrink: 0;
  width: min(380px, 100%);
  min-height: 43px;
  padding-block: var(--space-8);
}

.review-requests:disabled {
  background: var(--color-brand);
  color: var(--color-text-inverse);
}

.projects,
.subcontractors,
.other-tools {
  display: grid;
  gap: var(--space-16);
}

.projects {
  border-color: var(--color-border);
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
