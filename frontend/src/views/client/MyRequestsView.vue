<!--
  US-11 (RFS-27): the signed-in Client's requests, also those sent as a guest with the same email.
  US-25 (RFS-42) will add the quotes and open them from here.
-->
<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import FormPage from '@/components/FormPage.vue'
import { requireAccountToken } from '@/services/api'
import { getMyRequests } from '@/services/clientRequestService'
import type { ClientRequest } from '@/types/clientRequest'

const { t, locale } = useI18n()
const session = inject(accountSessionKey, null)

const state = ref<'loading' | 'ready' | 'error'>('loading')
const requests = ref<ClientRequest[]>([])

async function load() {
  state.value = 'loading'
  try {
    const token = await requireAccountToken(session)
    requests.value = await getMyRequests(token, locale.value)
    state.value = 'ready'
  } catch {
    state.value = 'error'
  }
}

onMounted(load)

function longDate(value: string) {
  return new Intl.DateTimeFormat(locale.value, { dateStyle: 'long' }).format(new Date(value))
}
</script>

<template>
  <FormPage>
    <template #heading>
      <h1>{{ t('myRequests.title') }}</h1>
    </template>

    <p v-if="state === 'loading'" role="status">{{ t('myRequests.loading') }}</p>

    <div v-else-if="state === 'error'" class="message">
      <p role="alert" data-test="my-requests-error">{{ t('myRequests.error') }}</p>
      <button type="button" data-test="my-requests-retry" @click="load">{{ t('myRequests.retry') }}</button>
    </div>

    <div v-else-if="requests.length === 0" class="message" data-test="my-requests-empty">
      <p>{{ t('myRequests.empty') }}</p>
      <RouterLink :to="{ name: 'quote-request' }">{{ t('app.requestQuote') }}</RouterLink>
    </div>

    <ul v-else>
      <li v-for="request in requests" :key="request.quoteRequestId" data-test="my-request">
        <div class="request-heading">
          <h2>{{ t(`form.projectTypes.${request.projectType}`) }}</h2>
          <span class="status" data-test="my-request-status">{{ t(`tracking.statuses.${request.status}`) }}</span>
        </div>
        <p data-test="my-request-date">{{ t('myRequests.sentOn', { date: longDate(request.requestedAt) }) }}</p>
        <p class="reference">{{ t('myRequests.reference', { reference: request.quoteRequestId }) }}</p>
      </li>
    </ul>
  </FormPage>
</template>

<style scoped>
ul {
  display: grid;
  gap: 16px;
  margin: 0;
  padding: 0;
  list-style: none;
}

li {
  display: grid;
  gap: 6px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-record);
}

li p {
  color: var(--color-text-muted);
}

.request-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
}

h2 {
  font-size: var(--font-size-h3);
}

.status {
  padding: 4px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-pale);
  color: var(--color-navy);
  font-size: var(--font-size-small);
  font-weight: 600;
}

.reference {
  font-size: var(--font-size-small);
  overflow-wrap: anywhere;
}

.message {
  display: grid;
  justify-items: start;
  gap: 16px;
}

.message a {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  color: var(--color-focus);
  font-weight: 600;
}
</style>
