<script setup lang="ts">
import { computed, inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import RecordRow from '@/components/RecordRow.vue'
import { requireAccountToken } from '@/services/api'
import { getProjectsAwaitingScheduling, type ProjectSummary } from '@/services/ownerProjectService'

const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const route = useRoute()
const scheduled = computed(() => route.query.status === 'SCHEDULED')
const projects = ref<ProjectSummary[]>([])
const loading = ref(false)
const failed = ref(false)
const statuses = ['CREATED', 'SCHEDULED'] as const

watch(scheduled, async (showScheduled, _previous, onCleanup) => {
  if (showScheduled) return
  let active = true
  onCleanup(() => { active = false })
  loading.value = true
  failed.value = false
  try {
    const token = await requireAccountToken(session)
    const results = await getProjectsAwaitingScheduling(token, locale.value)
    if (active) projects.value = results
  } catch {
    if (active) failed.value = true
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <div class="owner-main projects-page">
    <header class="projects-heading">
      <p>{{ t('owner.projects.context') }}</p>
      <h1>{{ t('owner.projects.title') }}</h1>
    </header>

    <nav class="project-views" :aria-label="t('owner.projects.views')">
      <RouterLink
        v-for="status in statuses"
        :key="status"
        :to="{ name: 'owner-projects', query: status === 'SCHEDULED' ? { status } : {} }"
        custom
        v-slot="{ href, navigate }"
      >
        <a
          :href="href"
          class="owner-button"
          tabindex="0"
          :class="{ 'owner-button--secondary': scheduled !== (status === 'SCHEDULED') }"
          :aria-current="scheduled === (status === 'SCHEDULED') ? 'page' : undefined"
          @click="navigate"
        >{{ t(status === 'SCHEDULED' ? 'owner.projects.scheduled' : 'owner.projects.awaiting') }}</a>
      </RouterLink>
    </nav>

    <p v-if="scheduled" class="owner-card" role="status">{{ t('owner.projects.scheduledUnavailable') }}</p>
    <p v-else-if="loading" role="status">{{ t('owner.projects.loading') }}</p>
    <p v-else-if="failed" class="owner-request-error" role="alert">{{ t('owner.projects.failed') }}</p>
    <p v-else-if="!projects.length" class="owner-card" role="status">{{ t('owner.projects.empty') }}</p>
    <ul v-else class="project-list">
      <li v-for="project in projects" :key="project.projectId">
        <RecordRow
          class="project-card"
          heading="h2"
          :heading-id="'project-' + project.projectId"
          :title="t('owner.projects.reference', { reference: project.projectReference, client: project.clientName })"
          :status="t('owner.projects.awaiting')"
        >
          <p>{{ t('owner.projects.address', project.serviceAddress) }}</p>
          <p>{{ t('owner.projects.quote', { reference: project.quoteReference }) }}</p>
        </RecordRow>
        <RouterLink
          :to="{ name: 'owner-project-details', params: { projectId: project.projectId } }"
          class="owner-button project-action"
          tabindex="0"
          :aria-describedby="'project-' + project.projectId"
        >{{ t('owner.projects.open') }}</RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.project-views {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-8);
}

.project-views .owner-button {
  width: auto;
  min-width: 122px;
  padding-inline: var(--space-16);
}

.project-views .owner-button:first-child {
  min-width: 132px;
}

.project-list {
  display: grid;
  gap: var(--space-24);
  margin: 0;
  padding: 0;
  list-style: none;
}

.project-list li {
  display: grid;
  gap: var(--space-24);
}
</style>
