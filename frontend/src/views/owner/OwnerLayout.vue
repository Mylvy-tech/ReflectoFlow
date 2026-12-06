<script setup lang="ts">
import { inject, watch } from 'vue'
import { useRouter } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'
import OwnerHeader from '@/components/OwnerHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import '@/assets/owner.css'

const session = inject(accountSessionKey, null)
const router = useRouter()

watch(
  () => session?.account.value?.role,
  (role) => {
    if (role !== 'OWNER') void router.replace({ name: 'quote-request' })
  },
)
</script>

<template>
  <div v-if="session?.account.value?.role === 'OWNER'" class="owner-layout">
    <OwnerHeader :session="session" />
    <RouterView />
    <SiteFooter owner-workspace />
  </div>
</template>
