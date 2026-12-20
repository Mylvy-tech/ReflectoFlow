<script setup lang="ts">
import { computed, inject, provide, shallowRef, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import OwnerHeader from '@/components/OwnerHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import type { SavedSubcontractor } from '@/types/subcontractor'
import { subcontractorConfirmationKey } from './subcontractorConfirmation'
import '@/assets/owner.css'
import '@/assets/owner-projects.css'

const session = inject(accountSessionKey, null)
const ownerSession = computed(() => session?.account.value?.role === 'OWNER' ? session : null)
const router = useRouter()
const route = useRoute()
const projectWorkspace = computed(() => route.meta.projectWorkspace === true)
const headerVariant = computed(() => {
  if (projectWorkspace.value) return 'projects'
  if (route.name === 'owner-dashboard') return 'dashboard'
  return undefined
})
const { t } = useI18n()
const mainContent = useTemplateRef<HTMLElement>('mainContent')
provide(subcontractorConfirmationKey, shallowRef<SavedSubcontractor | null>(null))

watch(
  ownerSession,
  (owner, previous) => {
    if (!owner) void router.replace({ name: previous ? 'home' : 'sign-in' })
  },
  { immediate: true },
)

watch(() => route.path, () => {
  if (projectWorkspace.value) mainContent.value?.focus({ preventScroll: true })
}, { flush: 'post' })
</script>

<template>
  <div v-if="ownerSession" class="owner-layout">
    <a href="#owner-content" class="owner-skip-link" @click.prevent="mainContent?.focus()">
      {{ t('owner.skipToContent') }}
    </a>
    <OwnerHeader :session="ownerSession" :variant="headerVariant" />
    <main id="owner-content" ref="mainContent" tabindex="-1">
      <RouterView />
    </main>
    <SiteFooter owner-workspace :show-contact="projectWorkspace" />
  </div>
</template>

