<script setup lang="ts">
import { UserButton, updateClerkOptions } from '@clerk/vue'

import { computed, inject, provide, watch, watchEffect } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import { clerkTexts } from '@/auth/clerkTexts'
import { safeReturnPath } from '@/auth/signInReturn'
import { useClerkAccountSession } from '@/auth/useClerkAccountSession'
import type { Role } from '@/composables/useAccount'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import SiteHeader from '@/components/SiteHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import '@/assets/site.css'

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
      localization: clerkTexts(language),
    })
  }
}

// The first page of each role, after sign-in (US-63)
const startPage: Record<Role, string> = {
  OWNER: 'owner-dashboard',
  SUBCONTRACTOR: 'subcontractor-work',
  CLIENT: 'quote-request',
}

watch(
  [isLoaded, isSignedIn, account, () => route.fullPath],
  async () => {
    if (!isLoaded.value) return

    // US-63: the home page is public, but an Owner or a Subcontractor who opens it
    // goes to their own workspace (RFS-46)
    if (route.name === 'home') {
      const role = isSignedIn.value ? account.value?.role : undefined
      if (role === 'OWNER' || role === 'SUBCONTRACTOR') {
        await router.replace({ name: startPage[role] })
      }
      return
    }

    const allowedRoles = route.meta.allowedRoles as Role[] | undefined
    if (!allowedRoles) return

    if (!isSignedIn.value) {
      if (route.meta.allowAnonymous !== true) {
        // US-18: a Client page (their quote) is opened again after sign-in
        const back = safeReturnPath(route.fullPath)
        await router.replace(back ? { name: 'sign-in', query: { redirect: back } } : '/sign-in')
      }
      return
    }

    if (!account.value) return

    // After sign-in (/start): go to the first page of this role
    if (route.name === 'account-start') {
      const back = account.value.role === 'CLIENT' ? safeReturnPath(route.query.redirect) : null
      await router.replace(back ?? { name: startPage[account.value.role] })
      return
    }

    if (!allowedRoles.includes(account.value.role)) {
      await router.replace('/forbidden')
    }
  },
  { immediate: true },
)
</script>

<template>
  <!--
    US-63: every public page (home, quote form, tracking, sign-in) has the site header
    and footer from Figma, so the logo and the links always lead back to the home page.
    Owner and Subcontractor pages (meta.portal) keep their own header.
  -->
  <div :class="{ 'site-layout': !route.meta.portal }">
    <SiteHeader v-if="!route.meta.portal" @language="setLanguage">
      <template v-if="isLoaded && isSignedIn" #account>
        <!-- US-11: a Client can always go back to their requests -->
        <RouterLink
          v-if="account?.role === 'CLIENT'"
          :to="{ name: 'client-requests' }"
          class="my-requests-link"
          data-test="my-requests-link"
        >
          {{ t('myRequests.title') }}
        </RouterLink>
        <UserButton />
      </template>
    </SiteHeader>

    <!-- The home page is public: it never waits for Clerk -->
    <RouterView v-if="route.meta.siteLayout" />

    <!-- US-66: a form page (meta.formPage) is full width: FormPage centers its own card -->
    <div v-else :class="{ 'page-content': !route.meta.portal && !route.meta.formPage }">
      <div v-if="clerk && !isLoaded" data-test="authentication-loading" class="account-status">
        {{ t('app.loadingAuthentication') }}
      </div>

      <div v-else-if="accountLoading" data-test="account-loading" class="account-status">
        {{ t('app.loadingAccount') }}
      </div>

      <div v-else-if="accountError" data-test="account-error" role="alert" class="account-status">
        {{ t('errors.account') }}
      </div>

      <!-- RFS-52: the worksheet page gets its own layout class -->
      <RouterView
        v-else-if="canAccessRoute"
        :class="{ 'site-evaluation-worksheet': route.meta.evaluationWorksheet }"
      />

      <div v-else class="account-status">
        {{ t('app.checkingAccess') }}
      </div>
    </div>

    <SiteFooter v-if="!route.meta.portal" />
  </div>
</template>

<style scoped>
.my-requests-link {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  color: var(--color-navy);
  font-weight: 600;
  text-decoration: none;
  white-space: nowrap;
}

.my-requests-link:hover {
  color: var(--color-focus);
}

/* The header is full at this width: the link goes on two lines */
@media (min-width: 1025px) and (max-width: 1250px) {
  .my-requests-link {
    width: min-content;
    line-height: 1.2;
    white-space: normal;
  }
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
