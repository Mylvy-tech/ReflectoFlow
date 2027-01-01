<script setup lang="ts">
import { computed, inject, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import AvailableSubcontractors from '@/components/owner/AvailableSubcontractors.vue'
import ProjectLocationAndDate from '@/components/owner/ProjectLocationAndDate.vue'
import RecordRow from '@/components/RecordRow.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { getProjectDetails, type ProjectDetails } from '@/services/ownerProjectService'

const props = defineProps<{ projectId: string }>()
const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const project = ref<ProjectDetails>()
const errorMessage = ref('')
const filmTypes = computed(() => project.value?.status === 'SCHEDULED'
  ? project.value.filmTypes.map(type => t('surfaceEvaluation.films.' + type)).join(', ')
  : '')

watch(() => props.projectId, async (projectId, _previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  project.value = undefined
  errorMessage.value = ''
  try {
    const token = await requireAccountToken(session)
    const result = await getProjectDetails(projectId, token, locale.value)
    if (active) project.value = result
  } catch (error) {
    if (active) {
      errorMessage.value = error instanceof ApiError && error.kind === 'not-found'
        ? 'owner.projects.details.notFound'
        : 'owner.projects.details.failed'
    }
  }
}, { immediate: true })
</script>

<template>
  <div class="owner-main projects-page">
    <header class="projects-heading">
      <p>{{ t('owner.projects.context') }}</p>
      <h1>
        {{ project
          ? t('owner.projects.reference', { reference: project.projectId, client: project.clientName })
          : t('owner.projects.details.title') }}
      </h1>
    </header>

    <RecordRow v-if="project"
      class="project-card"
      heading="h2"
      :title="t('owner.projects.details.title')"
      :status="t(project.status === 'SCHEDULED' ? 'owner.projects.scheduled' : 'owner.projects.awaiting')"
    >
      <p>{{ t('owner.projects.details.client', { client: project.clientName }) }}</p>
      <div v-if="project.status === 'CREATED'" class="project-quote">
        <p>{{ t('owner.projects.details.approvedQuote', { reference: project.quoteReference }) }}</p>
        <RouterLink
          :to="{ name: 'owner-project-quote', params: { projectId: project.projectId } }"
          class="owner-button owner-button--secondary"
        >
          {{ t('owner.projects.details.viewQuote') }}
        </RouterLink>
      </div>
      <ProjectLocationAndDate :project="project" />
      <template v-if="project.status === 'SCHEDULED'">
        <p>{{ t('owner.projects.windows', { count: project.windowCount }) }}</p>
        <p>{{ t('owner.projects.films', { types: filmTypes || '—' }) }}</p>
      </template>
      <p v-else>{{ t('owner.projects.details.installationDate') }}</p>
    </RecordRow>
    <p v-else-if="errorMessage" class="owner-request-error" role="alert">{{ t(errorMessage) }}</p>
    <p v-else role="status">{{ t('owner.projects.details.loading') }}</p>

    <AvailableSubcontractors v-if="project?.status === 'SCHEDULED'" :project-id="project.projectId" />

    <RouterLink
      :to="{ name: 'owner-projects', query: project?.status === 'SCHEDULED' ? { status: 'SCHEDULED' } : {} }"
      class="owner-button owner-button--secondary project-action"
      tabindex="0"
    >
      {{ t('owner.projects.details.back') }}
    </RouterLink>
  </div>
</template>

<style scoped>
.project-quote {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-8) var(--space-16);
}

.project-quote .owner-button {
  width: fit-content;
}

@media (max-width: 700px) {
  .project-quote {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
