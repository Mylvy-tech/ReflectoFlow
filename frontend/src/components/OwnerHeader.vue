<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AccountSession } from '@/auth/accountSession'
import { site } from '@/content/landing'

const props = defineProps<{ session: AccountSession }>()
const { t, locale } = useI18n()
const signingOut = ref(false)
const signOutFailed = ref(false)
const name = computed(() => props.session.account.value?.name)
const initials = computed(() =>
  name.value?.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join('').toUpperCase(),
)
const otherLanguage = computed(() => (locale.value === 'fr' ? 'en' : 'fr'))

function changeLanguage() {
  locale.value = otherLanguage.value
}

async function signOut() {
  if (signingOut.value) return
  signingOut.value = true
  signOutFailed.value = false
  try {
    await props.session.signOut()
  } catch {
    signOutFailed.value = true
  } finally {
    signingOut.value = false
  }
}
</script>

<template>
  <header class="owner-header">
    <RouterLink :to="{ name: 'owner-dashboard' }" class="owner-brand">
      <span class="owner-mark">
        <img src="/images/reflecto-prestige-logo.png" alt="" width="598" height="598" />
      </span>
      {{ site.name }}
    </RouterLink>

    <button
      class="owner-language"
      type="button"
      :aria-label="t('owner.changeLanguage')"
      @click="changeLanguage"
    >
      <span :lang="otherLanguage">{{ otherLanguage.toUpperCase() }}</span>
    </button>

    <nav class="owner-navigation" :aria-label="t('owner.navigation')">
      <RouterLink :to="{ name: 'owner-dashboard' }">
        <span class="desktop-label">{{ t('owner.dashboard') }}</span>
        <span class="mobile-label">{{ t('owner.mobileDashboard') }}</span>
      </RouterLink>
      <button type="button" disabled>
        <span class="desktop-label">{{ t('owner.incoming') }}</span>
        <span class="mobile-label">{{ t('owner.mobileIncoming') }}</span>
      </button>
      <button class="desktop-label" type="button" disabled>{{ t('owner.pricing') }}</button>
      <button class="desktop-label" type="button" disabled>{{ t('owner.reports') }}</button>
      <span v-if="name" class="owner-account desktop-label">
        <span aria-hidden="true">{{ initials }}</span>
        {{ name }}
      </span>
      <button type="button" :aria-disabled="signingOut" :aria-busy="signingOut" @click="signOut">
        {{ t('owner.signOut') }}
      </button>
    </nav>

  </header>
  <p v-if="signOutFailed" class="owner-request-error sign-out-error" role="alert">
    {{ t('owner.signOutError') }}
  </p>
</template>

<style scoped>
.owner-header {
  display: flex;
  align-items: center;
  min-height: 96px;
  gap: var(--space-8);
  padding: var(--space-24) var(--owner-gutter);
  background: var(--color-surface);
  box-shadow: var(--shadow-owner-header);
}

.sign-out-error {
  padding: var(--space-12) var(--owner-gutter);
  background: var(--color-error-background);
}

.owner-brand {
  display: flex;
  align-items: center;
  flex: 1;
  gap: var(--space-8);
  min-height: 48px;
  color: var(--color-heading);
  font-size: 17px;
  font-weight: 700;
  text-decoration: none;
}

.owner-mark {
  position: relative;
  display: block;
  flex: 0 0 36px;
  width: 36px;
  height: 36px;
  overflow: hidden;
  border-radius: var(--space-4);
}

.owner-mark img {
  position: absolute;
  top: -64.71%;
  left: -97.06%;
  width: 294.12%;
  max-width: none;
}

.owner-navigation {
  display: flex;
  align-items: center;
  gap: var(--space-8);
}

.owner-navigation a,
.owner-navigation button {
  display: inline-flex;
  align-items: center;
  min-height: 48px;
  padding: var(--space-8) var(--space-12);
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-heading);
  font-size: var(--font-size-button);
  font-weight: 600;
  text-decoration: none;
}

.owner-navigation a:hover,
.owner-navigation button:hover:not(:disabled),
.owner-language:hover:not(:disabled) {
  background: var(--color-background-mute);
  color: var(--color-heading);
}

.owner-account,
.owner-account span {
  display: inline-flex;
  align-items: center;
  border-radius: var(--radius-pill);
}

.owner-account {
  gap: var(--space-8);
  padding: var(--space-4) var(--space-12) var(--space-4) var(--space-4);
  background: var(--color-background);
  font-weight: 600;
}

.owner-account span {
  justify-content: center;
  width: 30px;
  height: 30px;
  background: var(--color-gold);
  font-size: var(--font-size-label);
}

.owner-language {
  order: 1;
  width: 80px;
  min-height: 44px;
  border-color: var(--color-border-hover);
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-heading);
}

.mobile-label {
  display: none;
}

@media (max-width: 900px) {
  .owner-header {
    display: grid;
    grid-template-columns: 1fr auto;
    min-height: 144px;
    row-gap: var(--space-16);
    padding-block: var(--space-16);
  }

  .owner-navigation {
    grid-area: 2 / 1 / 3 / -1;
    gap: var(--space-4);
  }

  .owner-navigation a,
  .owner-navigation button {
    padding-inline: var(--space-8);
  }

  .owner-language {
    grid-area: 1 / 2;
    width: clamp(56px, 26vw, 100px);
  }

  .owner-navigation .desktop-label {
    display: none;
  }

  .mobile-label {
    display: inline;
  }
}
</style>
