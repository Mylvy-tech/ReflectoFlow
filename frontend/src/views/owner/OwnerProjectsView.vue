<script setup lang="ts">
import { computed, inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import ProjectLocationAndDate from '@/components/owner/ProjectLocationAndDate.vue'
import RecordRow from '@/components/RecordRow.vue'
import { requireAccountToken } from '@/services/api'
import { getProjectsAwaitingScheduling, getScheduledProjects, type ProjectSummary } from '@/services/ownerProjectService'

const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const route = useRoute()
const currentView = computed(() => route.query.status === 'SCHEDULED' ? 'SCHEDULED' : 'CREATED')
const projects = ref<ProjectSummary[]>([])
const loading = ref(false)
const failed = ref(false)
const views = [
  { status: 'CREATED', label: 'owner.projects.awaiting', query: {} },
  { status: 'SCHEDULED', label: 'owner.projects.scheduledTab', query: { status: 'SCHEDULED' } },
] as const

watch(currentView, async (view, _previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  loading.value = true
  failed.value = false
  try {
    const token = await requireAccountToken(session)
    const load = view === 'SCHEDULED' ? getScheduledProjects : getProjectsAwaitingScheduling
    const results = await load(token, locale.value)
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
        v-for="view in views"
        :key="view.status"
        :to="{ name: 'owner-projects', query: view.query }"
        custom
        v-slot="{ href, navigate }"
      >
        <a
          :href="href"
          class="owner-button"
          tabindex="0"
          :class="{ 'owner-button--secondary': view.status !== currentView }"
          :aria-current="view.status === currentView ? 'page' : undefined"
          @click="navigate"
        >{{ t(view.label) }}</a>
      </RouterLink>
    </nav>

    <p v-if="loading" role="status">{{ t('owner.projects.loading') }}</p>
    <p v-else-if="failed" class="owner-request-error" role="alert">{{ t('owner.projects.failed') }}</p>
    <p v-else-if="!projects.length" class="owner-card" role="status">
      {{ t(currentView === 'SCHEDULED' ? 'owner.projects.scheduledEmpty' : 'owner.projects.empty') }}
    </p>
    <ul v-else class="project-list">
      <li v-for="project in projects" :key="project.projectId">
        <RecordRow
          class="project-card"
          heading="h2"
          :heading-id="'project-' + project.projectId"
          :title="t('owner.projects.reference', { reference: project.projectId, client: project.clientName })"
          :status="t(project.status === 'SCHEDULED' ? 'owner.projects.scheduled' : 'owner.projects.awaiting')"
        >
          <ProjectLocationAndDate :project="project" />
          <p v-if="project.status === 'CREATED'">{{ t('owner.projects.quote', { reference: project.quoteReference }) }}</p>
          <template #actions>
            <RouterLink
              :to="{ name: 'owner-project-details', params: { projectId: project.projectId } }"
              class="owner-button open-project"
              :aria-describedby="'project-' + project.projectId"
            >{{ t('owner.projects.open') }}</RouterLink>
          </template>
        </RecordRow>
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

.projects-page .open-project {
  align-self: flex-start;
  width: fit-content;
  margin-top: var(--space-4);
  padding-inline: var(--space-24);
}

@media (max-width: 700px) {
  .projects-page .open-project {
    width: 100%;
  }
}
</style>
