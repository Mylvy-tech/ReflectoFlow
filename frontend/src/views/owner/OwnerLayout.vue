<script setup lang="ts">
import { computed, inject, provide, shallowRef, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import OwnerHeader from '@/components/OwnerHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import type { SavedSubcontractor } from '@/types/subcontractor'
import { subcontractorConfirmationKey } from './subcontractorConfirmation'
import '@/assets/owner.css'

const session = inject(accountSessionKey, null)
const ownerSession = computed(() => session?.account.value?.role === 'OWNER' ? session : null)
const router = useRouter()
const { t } = useI18n()
const mainContent = useTemplateRef<HTMLElement>('mainContent')
provide(subcontractorConfirmationKey, shallowRef<SavedSubcontractor | null>(null))

watch(
  ownerSession,
  (owner) => {
    if (!owner) void router.replace({ name: 'quote-request' })
  },
  { immediate: true },
)
</script>

<template>
  <div v-if="ownerSession" class="owner-layout">
    <a href="#owner-content" class="owner-skip-link" @click.prevent="mainContent?.focus()">
      {{ t('owner.skipToContent') }}
    </a>
    <OwnerHeader :session="ownerSession" />
    <main id="owner-content" ref="mainContent" tabindex="-1">
      <RouterView />
    </main>
    <SiteFooter owner-workspace />
  </div>
</template>

<style scoped>
.owner-skip-link {
  position: absolute;
  z-index: 1;
  inset-block-start: var(--space-8);
  inset-inline-start: var(--owner-gutter);
  padding: var(--space-12) var(--space-16);
  border-radius: var(--radius-control);
  background: var(--color-brand);
  color: var(--color-text-inverse);
}

.owner-skip-link:not(:focus) {
  clip-path: inset(50%);
}
</style>
