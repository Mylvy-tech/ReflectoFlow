<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { getNewQuoteRequests } from '@/services/ownerQuoteRequestService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'

type LoadError = 'permission' | 'network' | 'server'

const session = inject(accountSessionKey, null)
const { t, d, locale } = useI18n()

const requests = ref<NewQuoteRequest[]>([])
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
    requests.value = await getNewQuoteRequests(token, locale.value)
  } catch (error) {
    requests.value = []
    loadError.value = loadErrorOf(error)
  } finally {
    loading.value = false
  }
}

function statusOf(request: NewQuoteRequest): string {
  return `${t(`form.projectTypes.${request.projectType}`)} · ${t('owner.newRequests.status')}`
}

function addressOf(request: NewQuoteRequest): string {
  return t('owner.newRequests.address', {
    street: request.street,
    city: request.city,
    province: request.province,
    postalCode: request.postalCode,
  })
}

onMounted(load)
</script>

<template>
  <section
    class="new-requests"
    aria-labelledby="new-requests-title"
    :aria-busy="loading"
  >
    <h2 id="new-requests-title">{{ t('owner.newRequests.title') }}</h2>

    <StatusNotice
      v-if="loading"
      :title="t('owner.newRequests.loading')"
      data-test="new-requests-loading"
    />

    <StatusNotice
      v-else-if="loadError"
      tone="error"
      :title="t(`owner.newRequests.errors.${loadError}.title`)"
      :message="t(`owner.newRequests.errors.${loadError}.message`)"
      data-test="new-requests-error"
    >
      <button
        v-if="loadError !== 'permission'"
        type="button"
        data-test="new-requests-retry"
        @click="load"
      >
        {{ t('owner.newRequests.retry') }}
      </button>
    </StatusNotice>

    <StatusNotice
      v-else-if="requests.length === 0"
      :title="t('owner.newRequests.empty.title')"
      :message="t('owner.newRequests.empty.message')"
      data-test="new-requests-empty"
    />

    <ul v-else class="request-list" role="list">
      <li
        v-for="request in requests"
        :key="request.quoteRequestId"
        data-test="new-request-row"
      >
        <RecordRow :title="request.name" :status="statusOf(request)">
          <p data-test="new-request-address">{{ addressOf(request) }}</p>
          <p>
            <i18n-t keypath="owner.newRequests.submittedAt" scope="global">
              <template #date>
                <time :datetime="request.requestedAt" data-test="new-request-date">
                  {{ d(new Date(request.requestedAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>
        </RecordRow>
        <RouterLink
          :to="{ name: 'owner-assign-site-evaluation', params: { quoteRequestId: request.quoteRequestId } }"
          class="owner-button assign-button"
          data-test="new-request-assign"
        >
          {{ t('owner.newRequests.assign') }}
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.new-requests {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.request-list {
  display: flex;
  flex-direction: column;
  gap: 32px;

  margin: 0;
  padding: 0;

  list-style: none;
}

.request-list > li {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.assign-button {
  width: min(420px, 100%);
}
</style>
