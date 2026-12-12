<script setup lang="ts">
import { inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { getAssignedSiteEvaluation } from '@/services/subcontractorWorkService'
import type { AssignedWork } from '@/types/subcontractorWork'
import { formatAddress } from '@/utils/formatAddress'
import { formatPhone } from '@/utils/formatPhone'

const props = defineProps<{ siteEvaluationId: string }>()
const session = inject(accountSessionKey, null)
const { t, d, locale } = useI18n()

const work = ref<AssignedWork | null>(null)
const loading = ref(true)
const loadError = ref<string | null>(null)

function loadErrorKey(error: unknown) {
  if (error instanceof ApiError && error.kind === 'not-found') return 'subcontractorWork.errors.notAssigned'
  if (error instanceof ApiError && error.kind === 'permission') return 'subcontractorWork.errors.permission'
  if (error instanceof ApiError && error.kind === 'network') return 'subcontractorWork.errors.network'
  return 'subcontractorWork.errors.loadOne'
}

watch(() => props.siteEvaluationId, async (siteEvaluationId, _previous, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  work.value = null
  loading.value = true
  loadError.value = null
  try {
    await session?.ensureLinked?.()
    const token = await requireAccountToken(session)
    const found = await getAssignedSiteEvaluation(Number(siteEvaluationId), token, locale.value)
    if (current) work.value = found
  } catch (error) {
    if (current) loadError.value = loadErrorKey(error)
  } finally {
    if (current) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <div class="owner-main detail-page">
    <div class="owner-page-heading">
      <p v-if="work">{{ work.clientName }}, {{ work.city }}</p>
      <p v-else>{{ t('subcontractorWork.workspace') }}</p>
      <h1>{{ t('subcontractorWork.detail.title') }}</h1>
    </div>

    <StatusNotice v-if="loading" :title="t('subcontractorWork.detail.loading')" data-test="detail-loading" />

    <StatusNotice v-else-if="loadError" tone="error" :title="t(loadError)" data-test="detail-load-error" />

    <template v-else-if="work">
      <p class="instructions">{{ t('subcontractorWork.detail.intro') }}</p>

      <RecordRow
        :title="t('subcontractorWork.types.SITE_EVALUATION')"
        :status="t(`subcontractorWork.status.${work.status}`)"
        data-test="detail-card"
      >
        <p>{{ t('subcontractorWork.detail.at', { client: work.clientName }) }}</p>
        <p><time :datetime="work.startsAt">{{ d(new Date(work.startsAt), 'submittedAt') }}</time></p>
        <p>
          {{ formatAddress(t, work) }} ·
          <a :href="`tel:${work.clientPhone}`" data-test="detail-phone">{{ formatPhone(work.clientPhone) }}</a>
        </p>
      </RecordRow>

      <section class="visit" aria-labelledby="visit-title">
        <h2 id="visit-title">{{ t('subcontractorWork.detail.visitTitle') }}</h2>
        <p>{{ t('subcontractorWork.detail.visitHelp') }}</p>
        <button type="button" class="owner-button" disabled>{{ t('subcontractorWork.detail.record') }}</button>
      </section>
    </template>

    <RouterLink :to="{ name: 'subcontractor-work' }" class="owner-button owner-button--secondary back" data-test="detail-back">
      {{ t('subcontractorWork.detail.back') }}
    </RouterLink>
  </div>
</template>

<style scoped>
.detail-page {
  display: grid;
  gap: var(--space-24);
}

.detail-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.visit {
  display: grid;
  gap: var(--space-12);
  justify-items: start;
  padding: var(--space-24);
  border-radius: var(--radius-record);
  background: var(--color-pale);
}

.back {
  justify-self: start;
}
</style>
