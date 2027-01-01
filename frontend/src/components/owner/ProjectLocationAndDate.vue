<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { installationWindow } from '@/utils/formatInstallationTime'
import type { ProjectSummary } from '@/services/ownerProjectService'

defineProps<{ project: ProjectSummary }>()
const { t, d, locale } = useI18n()
</script>

<template>
  <template v-if="project.status === 'SCHEDULED'">
    <p>{{ t('owner.projects.fullAddress', project.serviceAddress) }}</p>
    <p>
      <time :datetime="project.scheduledDate">
        {{ t('owner.projects.date', { date: d(project.scheduledDate, { dateStyle: 'long', timeZone: 'UTC' }) }) }}
      </time>
      <span> · {{ installationWindow(project.startsAt, project.endsAt, locale, project.timeZone) }}</span>
    </p>
  </template>
  <p v-else>{{ t('owner.projects.address', project.serviceAddress) }}</p>
</template>
