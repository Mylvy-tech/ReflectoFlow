<script setup lang="ts">
import { inject, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import SubcontractorResult from '@/components/SubcontractorResult.vue'
import { ApiError } from '@/services/api'
import { getSubcontractor, retrySubcontractorInvitation } from '@/services/subcontractorService'
import type { SavedSubcontractor } from '@/types/subcontractor'

const props = defineProps<{ id: number }>()
const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const heading = ref<HTMLHeadingElement | null>(null)
const record = ref<SavedSubcontractor | null>(null)
const loadFailed = ref(false)
const retrying = ref(false)
const retryFailed = ref(false)

watch(() => props.id, async (id, _previousId, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  record.value = null
  loadFailed.value = false
  retrying.value = false
  retryFailed.value = false
  try {
    const token = await session?.getToken()
    if (!token) throw new ApiError('permission')
    const saved = await getSubcontractor(id, token, locale.value)
    if (current) record.value = saved
  } catch {
    if (current) loadFailed.value = true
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
    if (!retryFailed.value) {
      await nextTick()
      heading.value?.focus({ preventScroll: true })
    }
  } catch {
    if (record.value === saved) {
      retryFailed.value = true
      retrying.value = false
    }
  }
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
    <template v-else-if="loadFailed">
      <p class="owner-request-error" role="alert">{{ t('owner.add.recordLoadError') }}</p>
      <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-button owner-button--secondary">
        {{ t('owner.add.back') }}
      </RouterLink>
    </template>
    <p v-else role="status">{{ t('owner.add.recordLoading') }}</p>
  </main>
</template>
