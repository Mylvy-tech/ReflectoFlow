<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { dismissNotification, listMyNotifications, listMyWork } from '@/services/subcontractorWorkService'
import type { AssignedWork, WorkNotification } from '@/types/subcontractorWork'
import { formatPhone } from '@/utils/formatPhone'

const EVALUATION_ROUTE = 'subcontractor-site-evaluation'

const session = inject(accountSessionKey, null)
const { t, d, locale } = useI18n()
const canOpenEvaluation = useRouter().hasRoute(EVALUATION_ROUTE)
const work = ref<AssignedWork[]>([])
const notifications = ref<WorkNotification[]>([])
const loading = ref(true)
const loadError = ref<string | null>(null)
const dismissError = ref(false)
const dismissing = ref<number | null>(null)

function address(place: Pick<AssignedWork, 'street' | 'city' | 'province' | 'postalCode'>) {
  return t('owner.newRequests.address', {
    street: place.street,
    city: place.city,
    province: place.province,
    postalCode: place.postalCode,
  })
}

function loadErrorKey(error: unknown) {
  if (error instanceof ApiError && error.kind === 'permission') return 'subcontractorWork.errors.permission'
  if (error instanceof ApiError && error.kind === 'network') return 'subcontractorWork.errors.network'
  return 'subcontractorWork.errors.load'
}

async function load() {
  loading.value = true
  loadError.value = null
  try {
    const token = await requireAccountToken(session)
    const [assigned, unread] = await Promise.all([
      listMyWork(token, locale.value),
      listMyNotifications(token, locale.value),
    ])
    work.value = assigned
    notifications.value = unread
  } catch (error) {
    loadError.value = loadErrorKey(error)
  } finally {
    loading.value = false
  }
}

async function dismiss(notification: WorkNotification) {
  if (dismissing.value !== null) return
  dismissing.value = notification.id
  dismissError.value = false
  try {
    const token = await requireAccountToken(session)
    await dismissNotification(notification.id, token, locale.value)
    notifications.value = notifications.value.filter((item) => item.id !== notification.id)
  } catch {
    dismissError.value = true
  } finally {
    dismissing.value = null
  }
}

onMounted(load)
</script>

<template>
  <div class="owner-main work-page">
    <div class="owner-page-heading">
      <p>{{ t('subcontractorWork.workspace') }}</p>
      <h1>{{ t('subcontractorWork.title') }}</h1>
    </div>

    <StatusNotice v-if="loading" :title="t('subcontractorWork.loading')" data-test="work-loading" />

    <StatusNotice v-else-if="loadError" tone="error" :title="t(loadError)" data-test="work-load-error">
      <button type="button" @click="load">{{ t('subcontractorWork.retry') }}</button>
    </StatusNotice>

    <template v-else>
      <section v-if="notifications.length" class="work-section" aria-labelledby="work-notifications-title">
        <h2 id="work-notifications-title">{{ t('subcontractorWork.notificationsTitle') }}</h2>
        <p v-if="dismissError" class="owner-request-error" role="alert" data-test="work-dismiss-error">
          {{ t('subcontractorWork.errors.dismiss') }}
        </p>
        <div
          v-for="notification in notifications"
          :key="notification.id"
          class="owner-notice owner-notice--warning work-notification"
          data-test="work-notification"
        >
          <p class="notice-title">{{ t(`subcontractorWork.notification.${notification.kind}`) }}</p>
          <p>{{ address(notification) }}</p>
          <p v-if="notification.kind === 'RESCHEDULED' && notification.newStartsAt">
            <i18n-t keypath="subcontractorWork.notification.movedFromTo" scope="global">
              <template #previous>
                <time :datetime="notification.previousStartsAt">
                  {{ d(new Date(notification.previousStartsAt), 'submittedAt') }}
                </time>
              </template>
              <template #next>
                <time :datetime="notification.newStartsAt">
                  {{ d(new Date(notification.newStartsAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>
          <p v-else>
            <i18n-t keypath="subcontractorWork.notification.wasPlannedOn" scope="global">
              <template #date>
                <time :datetime="notification.previousStartsAt">
                  {{ d(new Date(notification.previousStartsAt), 'submittedAt') }}
                </time>
              </template>
            </i18n-t>
          </p>
          <button
            type="button"
            class="owner-button owner-button--secondary"
            :aria-busy="dismissing === notification.id"
            :disabled="dismissing !== null"
            data-test="work-dismiss"
            @click="dismiss(notification)"
          >
            {{ t('subcontractorWork.dismiss') }}
          </button>
        </div>
      </section>

      <section class="work-section" aria-labelledby="work-list-title">
        <h2 id="work-list-title">{{ t('subcontractorWork.upcoming') }}</h2>
        <StatusNotice v-if="work.length === 0" :title="t('subcontractorWork.empty')" data-test="work-empty" />
        <ul v-else class="work-list">
          <li v-for="item in work" :key="item.id" data-test="work-item">
            <RecordRow :title="item.clientName" :status="t('subcontractorWork.types.SITE_EVALUATION')">
              <p><time :datetime="item.startsAt">{{ d(new Date(item.startsAt), 'submittedAt') }}</time></p>
              <p>{{ address(item) }}</p>
              <p><a :href="`tel:${item.clientPhone}`" data-test="work-phone">{{ formatPhone(item.clientPhone) }}</a></p>
            </RecordRow>
            <RouterLink
              v-if="canOpenEvaluation"
              :to="{ name: EVALUATION_ROUTE, params: { siteEvaluationId: item.id } }"
              class="owner-button owner-button--secondary work-open"
            >
              {{ t('subcontractorWork.open') }}
            </RouterLink>
          </li>
        </ul>
      </section>
    </template>
  </div>
</template>

<style scoped>
.work-page,
.work-section,
.work-list {
  display: grid;
  gap: var(--space-16);
}

.work-page h2 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
}

.work-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.work-list li {
  display: grid;
  gap: var(--space-12);
}

.work-open {
  justify-self: start;
}

.work-notification {
  display: grid;
  gap: var(--space-8);
  justify-items: start;
}
</style>
