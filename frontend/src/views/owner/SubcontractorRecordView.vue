<script setup lang="ts">
import { inject, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import SubcontractorResult from '@/components/SubcontractorResult.vue'
import { ApiError } from '@/services/api'
import { getSubcontractor, retrySubcontractorInvitation } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'
import { subcontractorConfirmationKey } from './subcontractorConfirmation'

const props = defineProps<{ id: number }>()
const session = inject(accountSessionKey, null)
const confirmation = inject(subcontractorConfirmationKey, null)
const { t, locale } = useI18n()
const heading = ref<HTMLHeadingElement | null>(null)
const record = ref<SavedSubcontractor | null>(null)
const loadError = ref<'owner.add.recordLoadError' | 'owner.add.recordUnavailable' | null>(null)
const retrying = ref(false)
const retryFailed = ref(false)

watch(() => props.id, async (id, _previousId, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  record.value = null
  loadError.value = null
  retrying.value = false
  retryFailed.value = false
  const justAdded = confirmation?.value
  try {
    const token = await session?.getToken()
    if (!token) throw new ApiError('permission')
    const saved = justAdded?.id === id ? justAdded : await getSubcontractor(id, token, locale.value)
    if (current) record.value = saved
  } catch (error) {
    if (current) {
      loadError.value = error instanceof ApiError && error.kind === 'not-found'
        ? 'owner.add.recordUnavailable' : 'owner.add.recordLoadError'
    }
  }
  await nextTick()
  if (current) heading.value?.focus({ preventScroll: true })
}, { immediate: true })

async function retryInvitation() {
  const saved = record.value
  if (!saved || retrying.value || saved.invitationStatus === 'SENT') return

  retrying.value = true
  retryFailed.value = false
  try {
    const token = await session?.getToken()
    if (!token) throw new ApiError('permission')
    const retried = await retrySubcontractorInvitation(saved.id, token, locale.value)
    if (record.value !== saved) return
    record.value = retried
    retrying.value = false
    retryFailed.value = retried.invitationStatus !== 'SENT'
    if (retryFailed.value) return
  } catch (error) {
    if (record.value !== saved) return
    retrying.value = false
    if (error instanceof ApiError && error.kind === 'not-found') {
      record.value = null
      loadError.value = 'owner.add.recordUnavailable'
    } else {
      retryFailed.value = true
      return
    }
  }
  await nextTick()
  if (props.id === saved.id) heading.value?.focus({ preventScroll: true })
}
</script>

<template>
  <main class="owner-main">
    <div class="owner-page-heading">
      <p>{{ t('owner.workspace') }} / {{ t('owner.subcontractors') }}</p>
      <h1 ref="heading" tabindex="-1">{{ t(record ? 'owner.add.added' : 'owner.add.record') }}</h1>
    </div>

    <SubcontractorResult
      v-if="record"
      :record="record"
      :retrying="retrying"
      :retry-failed="retryFailed"
      @retry="retryInvitation"
    />
    <template v-else-if="loadError">
      <p class="owner-request-error" role="alert">{{ t(loadError) }}</p>
      <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-button owner-button--secondary">
        {{ t('owner.add.back') }}
      </RouterLink>
    </template>
    <p v-else role="status">{{ t('owner.add.recordLoading') }}</p>
  </main>
</template>
