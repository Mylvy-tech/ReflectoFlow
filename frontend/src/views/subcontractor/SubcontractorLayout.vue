<script setup lang="ts">
import { computed, inject, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import OwnerHeader from '@/components/OwnerHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import '@/assets/owner.css'

const session = inject(accountSessionKey, null)
const subcontractorSession = computed(() =>
  session?.account.value?.role === 'SUBCONTRACTOR' ? session : null,
)
const router = useRouter()
const { t } = useI18n()
const mainContent = useTemplateRef<HTMLElement>('mainContent')

watch(
  subcontractorSession,
  (subcontractor, previous) => {
    if (!subcontractor) void router.replace({ name: previous ? 'home' : 'sign-in' })
  },
  { immediate: true },
)
</script>

<template>
  <div v-if="subcontractorSession" class="owner-layout">
    <a href="#subcontractor-content" class="owner-skip-link" @click.prevent="mainContent?.focus()">
      {{ t('owner.skipToContent') }}
    </a>
    <OwnerHeader :session="subcontractorSession" portal="subcontractor" />
    <main id="subcontractor-content" ref="mainContent" tabindex="-1">
      <RouterView />
    </main>
    <SiteFooter owner-workspace workspace-home="subcontractor-work" />
  </div>
</template>
