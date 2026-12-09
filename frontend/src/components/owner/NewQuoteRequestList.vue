<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useAuth } from '@clerk/vue'
import { useI18n } from 'vue-i18n'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { API_ERROR_KIND, ApiError, type ApiErrorKind } from '@/services/apiClient'
import { getNewQuoteRequests } from '@/services/ownerQuoteRequestService'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'

const { t, d } = useI18n()
const { getToken } = useAuth()

const requests = ref<NewQuoteRequest[]>([])
const loading = ref(true)
const errorKind = ref<ApiErrorKind | null>(null)

async function load() {
  loading.value = true
  errorKind.value = null
  try {
    requests.value = await getNewQuoteRequests(await getToken.value())
  } catch (error) {
    requests.value = []
    errorKind.value = error instanceof ApiError ? error.kind : API_ERROR_KIND.server
  } finally {
    loading.value = false
  }
}

function statusOf(request: NewQuoteRequest): string {
  return `${t(`form.projectTypes.${request.projectType}`)} · ${t('ownerDashboard.newRequests.status')}`
}

function addressOf(request: NewQuoteRequest): string {
  return t('ownerDashboard.newRequests.address', {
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
    <h2 id="new-requests-title">{{ t('ownerDashboard.newRequests.title') }}</h2>

    <StatusNotice
      v-if="loading"
      :title="t('ownerDashboard.newRequests.loading')"
      data-test="new-requests-loading"
    />

    <StatusNotice
      v-else-if="errorKind"
      tone="error"
      :title="t(`ownerDashboard.newRequests.errors.${errorKind}.title`)"
      :message="t(`ownerDashboard.newRequests.errors.${errorKind}.message`)"
      data-test="new-requests-error"
    >
      <button
        v-if="errorKind !== API_ERROR_KIND.unauthorized"
        type="button"
        data-test="new-requests-retry"
        @click="load"
      >
        {{ t('ownerDashboard.newRequests.retry') }}
      </button>
    </StatusNotice>

    <StatusNotice
      v-else-if="requests.length === 0"
      :title="t('ownerDashboard.newRequests.empty.title')"
      :message="t('ownerDashboard.newRequests.empty.message')"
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
            <i18n-t keypath="ownerDashboard.newRequests.submittedAt" scope="global">
              <template #date>
                <time :datetime="request.requestedAt" data-test="new-request-date">
                  {{ d(new Date(request.requestedAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>
        </RecordRow>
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
  gap: 16px;

  margin: 0;
  padding: 0;

  list-style: none;
}
</style>
