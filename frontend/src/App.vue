<script setup lang="ts">
import { UserButton, updateClerkOptions } from '@clerk/vue'

import { computed, inject, provide, watch, watchEffect } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import { useClerkAccountSession } from '@/auth/useClerkAccountSession'
import type { Role } from '@/composables/useAccount'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import { frFR, enUS } from '@clerk/localizations'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const testSession = inject(accountSessionKey, null)
const clerk = testSession ? null : useClerkAccountSession()
if (clerk) provide(accountSessionKey, clerk.session)

const isLoaded = computed(() => clerk?.isLoaded.value ?? false)
const isSignedIn = computed(() => clerk?.isSignedIn.value ?? false)
const account = computed(() => clerk?.session.account.value ?? null)
const accountLoading = computed(() => clerk?.accountLoading.value ?? false)
const accountError = computed(() => clerk?.accountError.value ?? false)

watch(
  () => (testSession ?? clerk?.session)?.account.value?.role,
  (role, previous) => {
    if (previous === 'SUBCONTRACTOR' && role !== previous) useSiteEvaluationStore().$reset()
  },
  { flush: 'sync' },
)

const canAccessRoute = computed(() => {
  const allowedRoles = route.meta.allowedRoles as Role[] | undefined

  if (!clerk || !allowedRoles) return true
  if (!isLoaded.value) return false

  if (!isSignedIn.value) {
    return route.meta.allowAnonymous === true
  }

  return account.value !== null && allowedRoles.includes(account.value.role)
})

watchEffect(() => {
  document.documentElement.lang = locale.value
})

function setLanguage(language: 'fr' | 'en') {
  locale.value = language

  if (isLoaded.value) {
    updateClerkOptions({
      localization: language === 'fr' ? frFR : enUS,
    })
  }
}

watch(
  [isLoaded, isSignedIn, account, () => route.fullPath],
  async () => {
    if (!isLoaded.value) return

    const allowedRoles = route.meta.allowedRoles as Role[] | undefined
    if (!allowedRoles) return

    if (!isSignedIn.value) {
      if (route.meta.allowAnonymous !== true) {
        await router.replace('/sign-in')
      }
      return
    }

    if (!account.value) return

    if (account.value.role === 'OWNER' && route.redirectedFrom?.path === '/') {
      await router.replace({ name: 'owner-dashboard' })
    } else if (account.value.role === 'SUBCONTRACTOR' && route.redirectedFrom?.path === '/') {
      await router.replace({ name: 'subcontractor-work' })
    } else if (!allowedRoles.includes(account.value.role)) {
      await router.replace('/forbidden')
    }
  },
  { immediate: true },
)
</script>

<template>
  <header v-if="!route.meta.portal" class="app-header">
    <RouterLink to="/quote-request" class="brand">
      {{ t('app.title') }}
    </RouterLink>

    <nav
      class="language-switch"
      :aria-label="t('app.language')"
    >
      <button
        type="button"
        lang="fr"
        :aria-pressed="locale === 'fr'"
        data-test="language-fr"
        @click="setLanguage('fr')"
      >
        FR
      </button>

      <button
        type="button"
        lang="en"
        :aria-pressed="locale === 'en'"
        data-test="language-en"
        @click="setLanguage('en')"
      >
        EN
      </button>
    </nav>

    <template v-if="isLoaded">
      <UserButton v-if="isSignedIn" />
      <RouterLink v-else to="/sign-in" class="sign-in-button">
        {{ t('app.signIn') }}
      </RouterLink>
    </template>
  </header>

  <div v-if="clerk && !isLoaded" data-test="authentication-loading" class="account-status">
    {{ t('app.loadingAuthentication') }}
  </div>

  <div v-else-if="accountLoading" data-test="account-loading" class="account-status">
    {{ t('app.loadingAccount') }}
  </div>

  <div v-else-if="accountError" data-test="account-error" role="alert" class="account-status">
    {{ t('errors.account') }}
  </div>

  <RouterView v-else-if="canAccessRoute" :class="{ 'site-evaluation-worksheet': route.meta.evaluationWorksheet }" />

  <div v-else class="account-status">
    {{ t('app.checkingAccess') }}
  </div>
</template>

<style scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;

  width: 100%;
  max-width: 800px;
  margin: 0 auto 40px;
  padding-bottom: 24px;

  border-bottom: 1px solid var(--color-border);
}

.brand {
  min-width: 0;

  color: var(--color-heading);
  font-size: clamp(18px, 3vw, 22px);
  font-weight: 800;
  line-height: 1.25;
  letter-spacing: -0.035em;
  text-decoration: none;
  overflow-wrap: anywhere;
}

.brand:hover {
  color: var(--color-primary-hover);
}

.language-switch {
  display: flex;
  flex-shrink: 0;
  gap: 4px;

  padding: 4px;

  border: 1px solid var(--color-border);
  border-radius: 12px;

  background: var(--color-surface);
}

.language-switch button {
  min-width: 44px;
  min-height: 40px;
  padding: 8px 10px;

  border: 1px solid transparent;
  border-radius: 8px;

  background: transparent;
  color: var(--color-text-muted);

  font-size: 14px;
  font-weight: 600;
}

.language-switch button:hover {
  background: var(--color-background-mute);
  color: var(--color-heading);
}

.language-switch button[aria-pressed='true'] {
  background: var(--color-primary);
  color: var(--color-text-inverse);
}

.language-switch button[aria-pressed='true']:hover {
  background: var(--color-primary-hover);
}

@media (max-width: 600px) {
  .app-header {
    gap: 16px;
    margin-bottom: 28px;
    padding-bottom: 20px;
  }
}

.sign-in-button {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    background-color: #2563eb;
    color: white;
    padding: 10px 20px;
    border: none;
    border-radius: 8px;
    text-decoration: none;
    font-weight: 600;
    cursor: pointer;
}

.sign-in-button:hover {
    background-color: #1d4ed8;
}

.account-status {
  display: flex;
  justify-content: center;
  align-items: flex-start;

  width: 100%;
  max-width: 800px;
  margin: 0 auto;

  text-align: center;
}
</style>
