<script setup lang="ts">
import { computed, inject, provide, shallowRef, watch } from 'vue'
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
    <OwnerHeader :session="ownerSession" />
    <RouterView />
    <SiteFooter owner-workspace />
  </div>
</template>
