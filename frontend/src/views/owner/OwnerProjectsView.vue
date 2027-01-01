<script setup lang="ts">
import { inject, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import ProjectLocationAndDate from '@/components/owner/ProjectLocationAndDate.vue'
import RecordRow from '@/components/RecordRow.vue'
import { requireAccountToken } from '@/services/api'
import { getScheduledProjects, type ScheduledProject } from '@/services/ownerProjectService'

const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const projects = ref<ScheduledProject[]>([])
const loading = ref(true)
const failed = ref(false)

onMounted(async () => {
  try {
    const token = await requireAccountToken(session)
    projects.value = await getScheduledProjects(token, locale.value)
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="owner-main projects-page">
    <header class="projects-heading">
      <p>{{ t('owner.projects.context') }}</p>
      <h1>{{ t('owner.projects.title') }}</h1>
    </header>

    <h2>{{ t('owner.projects.toPlan') }}</h2>

    <p v-if="loading" role="status">{{ t('owner.projects.loading') }}</p>
    <p v-else-if="failed" class="owner-request-error" role="alert">{{ t('owner.projects.failed') }}</p>
    <p v-else-if="!projects.length" class="owner-card" role="status">{{ t('owner.projects.empty') }}</p>
    <ul v-else class="project-list">
      <li v-for="project in projects" :key="project.projectId">
        <RecordRow
          class="project-card"
          heading="h3"
          :heading-id="'project-' + project.projectId"
          :title="t('owner.projects.reference', { reference: project.projectId, client: project.clientName })"
          :status="t('owner.projects.scheduled')"
        >
          <ProjectLocationAndDate :project="project" />
          <template #actions>
            <RouterLink
              :to="{
                name: 'owner-project-details',
                params: { projectId: project.projectId },
                query: { status: 'SCHEDULED' },
              }"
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
