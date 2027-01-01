<script setup lang="ts">
import { inject, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import AvailabilityList from '@/components/AvailabilityList.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import SubcontractorResult from '@/components/SubcontractorResult.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { listSubcontractorAvailabilities } from '@/services/subcontractorAvailabilityService'
import { getSubcontractor, retrySubcontractorInvitation } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'
import type { SubcontractorAvailabilities } from '@/types/subcontractorAvailability'
import { subcontractorConfirmationKey } from './subcontractorConfirmation'

const props = defineProps<{ id: number }>()
const session = inject(accountSessionKey, null)
const confirmation = inject(subcontractorConfirmationKey, null)
const { t, locale } = useI18n()
const heading = ref<HTMLHeadingElement | null>(null)
const record = ref<SavedSubcontractor | null>(null)
const loadError = ref<string | null>(null)
const retrying = ref(false)
const retryFailed = ref(false)
const upcoming = ref<SubcontractorAvailabilities | null>(null)
const availabilityLoadFailed = ref(false)

watch(() => props.id, async (id, _previousId, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  record.value = null
  loadError.value = null
  retrying.value = false
  retryFailed.value = false
  const justAdded = confirmation?.value
  if (justAdded?.id === id) {
    record.value = justAdded
  } else {
    try {
      const token = await requireAccountToken(session)
      const saved = await getSubcontractor(id, token, locale.value)
      if (current) record.value = saved
    } catch (error) {
      if (current) loadError.value = recordAccessError(error) ?? 'owner.add.recordLoadError'
    }
  }
  await nextTick()
  if (current) heading.value?.focus({ preventScroll: true })
}, { immediate: true })

watch(() => record.value?.id, async (id, _previousId, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  upcoming.value = null
  availabilityLoadFailed.value = false
  if (id === undefined) return
  try {
    const token = await requireAccountToken(session)
    const saved = await listSubcontractorAvailabilities(id, token, locale.value)
    if (current) upcoming.value = saved
  } catch {
    if (current) availabilityLoadFailed.value = true
  }
}, { immediate: true })

async function retryInvitation() {
  const saved = record.value
  if (!saved || retrying.value || saved.invitationStatus === 'SENT') return

  retrying.value = true
  retryFailed.value = false
  try {
    const token = await requireAccountToken(session)
    const retried = await retrySubcontractorInvitation(saved.id, token, locale.value)
    if (record.value !== saved) return
    record.value = retried
    retrying.value = false
    retryFailed.value = retried.invitationStatus !== 'SENT'
    if (retryFailed.value) return
  } catch (error) {
    if (record.value !== saved) return
    retrying.value = false
    const accessError = recordAccessError(error)
    if (!accessError) {
      retryFailed.value = true
      return
    }
    record.value = null
    loadError.value = accessError
  }
  await nextTick()
  if (props.id === saved.id) heading.value?.focus({ preventScroll: true })
}

function recordAccessError(error: unknown): string | null {
  if (!(error instanceof ApiError)) return null
  if (error.kind === 'not-found') return 'owner.add.recordUnavailable'
  if (error.kind === 'permission') return 'owner.add.recordPermissionDenied'
  return null
}
</script>

<template>
  <div class="owner-main">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }} / {{ t('owner.subcontractors') }}</p>
      <h1 ref="heading" tabindex="-1">{{ t(record ? 'owner.add.added' : 'owner.add.record') }}</h1>
    </div>

    <template v-if="record">
      <SubcontractorResult
        :record="record"
        :retrying="retrying"
        :retry-failed="retryFailed"
        @retry="retryInvitation"
      />
      <section class="record-availability" aria-labelledby="record-availability-title">
        <h2 id="record-availability-title">{{ t('availability.owner.title') }}</h2>
        <p v-if="availabilityLoadFailed" class="owner-request-error" data-test="record-availability-error">
          {{ t('availability.owner.loadError') }}
        </p>
        <StatusNotice v-else-if="upcoming === null" :title="t('availability.owner.loading')" />
        <StatusNotice
          v-else-if="upcoming.availabilities.length === 0"
          :title="t('availability.owner.empty')"
          data-test="record-availability-empty"
        />
        <AvailabilityList
          v-else
          :availabilities="upcoming.availabilities"
          :time-zone="upcoming.timeZone"
        />
      </section>
    </template>
    <template v-else-if="loadError">
      <p class="owner-request-error" role="alert">{{ t(loadError) }}</p>
      <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-button owner-button--secondary">
        {{ t('owner.add.back') }}
      </RouterLink>
    </template>
    <p v-else role="status">{{ t('owner.add.recordLoading') }}</p>
  </div>
</template>

<style scoped>
.record-availability {
  display: grid;
  gap: var(--space-12);
}

.record-availability h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}
</style>
