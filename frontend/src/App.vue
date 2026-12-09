<script setup lang="ts">
import { UserButton } from '@clerk/vue'
import { computed, inject, provide, watchEffect } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { accountSessionKey } from '@/auth/accountSession'
import { useClerkAccountSession } from '@/auth/useClerkAccountSession'
import type { Role } from '@/composables/useAccount'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const testSession = inject(accountSessionKey, null)
const clerk = testSession ? null : useClerkAccountSession()
if (clerk) provide(accountSessionKey, clerk.session)

const allowedRoles = computed(() => route.meta.allowedRoles as Role[] | undefined)
const clerkRole = computed(() => clerk?.session.account.value?.role)
const canAccessRoute = computed(() => {
  if (!clerk || !allowedRoles.value) return true
  if (!clerk.isLoaded.value) return false
  if (!clerk.isSignedIn.value) return route.meta.allowAnonymous === true
  return clerkRole.value !== undefined && allowedRoles.value.includes(clerkRole.value)
})

watchEffect(() => {
  if (!clerk?.isLoaded.value || !allowedRoles.value) return
  if (!clerk.isSignedIn.value) {
    if (!route.meta.allowAnonymous) void router.replace({ name: 'sign-in' })
    return
  }
  const role = clerkRole.value
  if (!role) return
  if (role === 'OWNER' && route.redirectedFrom?.path === '/') {
    void router.replace({ name: 'owner-dashboard' })
  } else if (!allowedRoles.value.includes(role)) {
    void router.replace({ name: 'forbidden' })
  }
})

watchEffect(() => {
  document.documentElement.lang = locale.value
})

function setLanguage(language: 'fr' | 'en') {
  locale.value = language
}
</script>

<template>
  <header v-if="!route.meta.ownerOnly" class="app-header">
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

    <template v-if="clerk?.isLoaded.value">
      <UserButton v-if="clerk.isSignedIn.value" />
      <RouterLink v-else :to="{ name: 'sign-in' }" class="sign-in-button">
        {{ t('app.signIn') }}
      </RouterLink>
    </template>
  </header>

  <RouterView v-if="canAccessRoute" />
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

.sign-in-button {
  padding: 10px 20px;
  border-radius: 8px;
  background: var(--color-primary);
  color: var(--color-text-inverse);
  font-weight: 600;
  text-decoration: none;
}

@media (max-width: 600px) {
  .app-header {
    gap: 16px;
    margin-bottom: 28px;
    padding-bottom: 20px;
  }
}
</style>
