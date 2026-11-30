<script setup lang="ts">
import { computed, watchEffect } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import SiteHeader from '@/components/SiteHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import { useLandingContent } from '@/content/landing'

const route = useRoute()
const { content, text, locale } = useLandingContent()

const isHome = computed(() => route.path === '/')

watchEffect(() => {
  document.documentElement.lang = locale.value
})
</script>

<template>
  <a class="skip-link" href="#main-content">
    {{ text(content.nav.skip) }}
  </a>

  <SiteHeader />

  <RouterView v-slot="{ Component }">
    <component :is="Component" v-if="isHome" />

    <div
      v-else
      id="main-content"
      class="app-page"
      tabindex="-1"
    >
      <component :is="Component" />
    </div>
  </RouterView>

  <SiteFooter />
</template>
