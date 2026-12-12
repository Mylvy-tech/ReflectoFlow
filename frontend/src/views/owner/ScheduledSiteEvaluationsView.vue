<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { listScheduledSiteEvaluations } from '@/services/siteEvaluationService'
import type { ScheduledSiteEvaluation } from '@/types/siteEvaluation'

type LoadError = 'permission' | 'network' | 'server'

const session = inject(accountSessionKey, null)
const { t, d, locale } = useI18n()

const evaluations = ref<ScheduledSiteEvaluation[]>([])
const loading = ref(true)
const loadError = ref<LoadError | null>(null)

function loadErrorOf(error: unknown): LoadError {
  if (error instanceof ApiError && (error.kind === 'permission' || error.kind === 'network')) return error.kind
  return 'server'
}

async function load() {
  loading.value = true
  loadError.value = null
  try {
    const token = await requireAccountToken(session)
    evaluations.value = await listScheduledSiteEvaluations(token, locale.value)
  } catch (error) {
    evaluations.value = []
    loadError.value = loadErrorOf(error)
  } finally {
    loading.value = false
  }
}

function addressOf(evaluation: ScheduledSiteEvaluation): string {
  return t('owner.newRequests.address', {
    street: evaluation.street,
    city: evaluation.city,
    province: evaluation.province,
    postalCode: evaluation.postalCode,
  })
}

function hasStarted(evaluation: ScheduledSiteEvaluation): boolean {
  return new Date(evaluation.startsAt).getTime() <= Date.now()
}

onMounted(load)
</script>

<template>
  <div class="owner-main">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }}</p>
      <h1>{{ t('owner.scheduledEvaluations.title') }}</h1>
    </div>

    <section class="scheduled" aria-labelledby="scheduled-title" :aria-busy="loading">
      <h2 id="scheduled-title">{{ t('owner.scheduledEvaluations.upcoming') }}</h2>

      <StatusNotice v-if="loading" :title="t('owner.scheduledEvaluations.loading')" data-test="scheduled-loading" />

      <StatusNotice
        v-else-if="loadError"
        tone="error"
        :title="t(`owner.newRequests.errors.${loadError}.title`)"
        :message="t(`owner.newRequests.errors.${loadError}.message`)"
        data-test="scheduled-error"
      >
        <button v-if="loadError !== 'permission'" type="button" data-test="scheduled-retry" @click="load">
          {{ t('owner.newRequests.retry') }}
        </button>
      </StatusNotice>

      <StatusNotice
        v-else-if="evaluations.length === 0"
        :title="t('owner.scheduledEvaluations.empty')"
        data-test="scheduled-empty"
      />

      <ul v-else class="scheduled-list" role="list">
        <li v-for="evaluation in evaluations" :key="evaluation.id" data-test="scheduled-row">
          <RecordRow :title="evaluation.clientName" :status="t('siteEvaluation.scheduledStatus')">
            <p>
              <time :datetime="evaluation.startsAt">{{ d(new Date(evaluation.startsAt), 'submittedAt') }}</time>
            </p>
            <p>{{ evaluation.subcontractorName }}</p>
            <p>{{ addressOf(evaluation) }}</p>
          </RecordRow>
          <RouterLink
            v-if="!hasStarted(evaluation)"
            :to="{ name: 'owner-edit-site-evaluation', params: { siteEvaluationId: evaluation.id } }"
            class="owner-button owner-button--secondary change-button"
            data-test="scheduled-change"
          >
            {{ t('owner.scheduledEvaluations.change') }}
          </RouterLink>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.scheduled,
.scheduled-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.scheduled-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.scheduled-list li {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.change-button {
  align-self: flex-start;
}
</style>
