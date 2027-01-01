<script setup lang="ts">
import { inject, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import StatusNotice from '@/components/StatusNotice.vue'
import { ApiError, requireAccountToken } from '@/services/api'
import { getAvailableSubcontractors, type AvailableSubcontractor } from '@/services/ownerProjectService'

const props = defineProps<{ projectId: number }>()
const session = inject(accountSessionKey, null)
const { t, locale } = useI18n()
const subcontractors = ref<AvailableSubcontractor[] | null>(null)
const checking = ref(false)
const errorKey = ref<string | null>(null)

function errorKeyOf(error: unknown) {
  if (error instanceof ApiError && error.code === 'installation.project.notAssignable') {
    return 'owner.projects.availability.notAssignable'
  }
  if (error instanceof ApiError && error.kind === 'network') return 'owner.projects.availability.network'
  return 'owner.projects.availability.failed'
}

async function check() {
  if (checking.value) return
  checking.value = true
  errorKey.value = null
  try {
    const token = await requireAccountToken(session)
    subcontractors.value = await getAvailableSubcontractors(props.projectId, token, locale.value)
  } catch (error) {
    subcontractors.value = null
    errorKey.value = errorKeyOf(error)
  } finally {
    checking.value = false
  }
}
</script>

<template>
  <section class="available-subcontractors" aria-labelledby="available-subcontractors-title">
    <h2 id="available-subcontractors-title">{{ t('owner.projects.availability.title') }}</h2>
    <p>{{ t('owner.projects.availability.intro') }}</p>
    <button
      type="button"
      class="owner-button available-check"
      :disabled="checking"
      :aria-busy="checking"
      data-test="check-availability"
      @click="check"
    >
      {{ t(checking ? 'owner.projects.availability.checking' : 'owner.projects.availability.check') }}
    </button>
    <StatusNotice v-if="errorKey" tone="error" :title="t(errorKey)" data-test="availability-error" />
    <StatusNotice
      v-else-if="subcontractors?.length === 0"
      :title="t('owner.projects.availability.none')"
      :message="t('owner.projects.availability.noneHint')"
      data-test="availability-none"
    />
    <ul v-else-if="subcontractors" class="available-list" aria-live="polite">
      <li
        v-for="subcontractor in subcontractors"
        :key="subcontractor.id"
        class="owner-card"
        data-test="available-subcontractor"
      >
        {{ subcontractor.fullName }}
      </li>
    </ul>
  </section>
</template>

<style scoped>
.available-subcontractors {
  display: grid;
  gap: var(--space-12);
}

.available-subcontractors h2 {
  margin: 0;
  color: var(--color-heading);
}

.available-check {
  width: fit-content;
}

.available-list {
  display: grid;
  gap: var(--space-8);
  margin: 0;
  padding: 0;
  list-style: none;
}

@media (max-width: 700px) {
  .available-check {
    width: 100%;
  }
}
</style>
