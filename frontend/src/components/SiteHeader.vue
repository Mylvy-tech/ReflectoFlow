<script setup lang="ts">
import { computed, inject, nextTick, ref, watch } from 'vue'
import { accountSessionKey } from '@/auth/accountSession'
import { useI18n } from 'vue-i18n'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { site } from '@/content/landing'

defineProps<{ signedIn: boolean }>()

const route = useRoute()
const router = useRouter()
const { locale, t: translate } = useI18n({ useScope: 'global' })
const session = inject(accountSessionKey, null)

const signingOut = ref(false)
const signOutFailed = ref(false)
const menuOpen = ref(false)
const menuButton = ref<HTMLButtonElement | null>(null)
const panel = ref<HTMLElement | null>(null)

// Bound with :src so the compiler keeps them as public URLs (files in public/images)
const icons = {
  logo: '/images/logo-mark.png',
  pin: '/images/icons/pin.svg',
  phone: '/images/icons/phone-light.svg',
  mail: '/images/icons/mail.svg',
  instagram: '/images/icons/instagram.svg',
}

const sectionLinks = [
  { hash: '#services', fr: 'Services', en: 'Services' },
  { hash: '#projects', fr: 'Réalisations', en: 'Projects' },
  { hash: '#about', fr: 'À propos', en: 'About' },
  { hash: '#faq', fr: 'FAQ', en: 'FAQ' },
  { hash: '#contact', fr: 'Contact', en: 'Contact' },
]

const isFrench = computed(() =>
  locale.value.toLowerCase().startsWith('fr'),
)

const t = (fr: string, en: string) => (isFrench.value ? fr : en)

function closeMenu(returnFocus = false) {
  menuOpen.value = false

  if (returnFocus) {
    menuButton.value?.focus()
  }
}

async function signOut() {
  if (!session || signingOut.value) return
  signingOut.value = true
  signOutFailed.value = false
  try {
    await session.signOut()
    closeMenu()
    await router.replace({ name: 'home' })
  } catch {
    signOutFailed.value = true
  } finally {
    signingOut.value = false
  }
}

// The menu panel comes before its button in the page, so the next Tab would skip it.
// When the menu opens, the focus goes to its first link.
async function toggleMenu() {
  menuOpen.value = !menuOpen.value

  if (menuOpen.value) {
    await nextTick()
    panel.value?.querySelector<HTMLElement>('a[href]')?.focus()
  }
}

// App.vue changes the language (it also switches the Clerk sign-in box, RFS-89)
const emit = defineEmits<{ language: [language: 'fr' | 'en'] }>()

function toggleLanguage() {
  emit('language', isFrench.value ? 'en' : 'fr')
}

watch(
  () => route.fullPath,
  () => closeMenu(),
)
</script>

<template>
  <header
    class="site-header"
    @keydown.esc="closeMenu(true)"
  >
    <div class="top-bar">
      <div class="container top-bar-inner">
        <p class="service-area">
          <img :src="icons.pin" alt="" width="14" height="14" />
          {{
            t(
              'Montréal et Rive-Sud · Service mobile à domicile · Soumission gratuite',
              'Montréal and South Shore · Mobile on-site service · Free quote',
            )
          }}
        </p>

        <a class="mobile-phone" :href="site.phoneHref">
          <img :src="icons.phone" alt="" width="14" height="14" />
          {{ site.phone }}
        </a>

        <div class="top-contact">
          <a class="top-email" :href="site.emailHref">
            <img :src="icons.mail" alt="" width="14" height="14" />
            {{ site.email }}
          </a>

          <a
            :href="site.instagramHref"
            target="_blank"
            rel="noopener noreferrer"
          >
            <img :src="icons.instagram" alt="" width="14" height="14" />
            {{ site.instagram }}
          </a>
        </div>
      </div>
    </div>

    <div class="container main-bar">
      <RouterLink
        to="/"
        class="brand"
        @click="closeMenu()"
      >
        <img
          :src="icons.logo"
          alt=""
          width="40"
          height="40"
        />

        <span class="brand-copy">
          <span class="brand-name">{{ site.name }}</span>
          <span class="brand-subtitle">
            {{ t('Pellicules pour vitres', 'Window films') }}
          </span>
        </span>
      </RouterLink>

      <div
        id="site-navigation-panel"
        ref="panel"
        class="header-panel"
        :class="{ 'is-open': menuOpen }"
      >
        <nav :aria-label="t('Navigation principale', 'Main navigation')">
          <RouterLink
            class="mobile-home"
            to="/"
            @click="closeMenu()"
          >
            {{ t('Accueil', 'Home') }}
          </RouterLink>

          <!--
            US-63: links to the sections of the home page (Figma header).
            Vue Router ignores the #section when it marks the current page, so these
            links would all say aria-current="page" on the home page. "custom" lets us
            write the <a> ourselves, without aria-current: only "Accueil" has it.
          -->
          <RouterLink
            v-for="link in sectionLinks"
            :key="link.hash"
            v-slot="{ href, navigate }"
            :to="{ path: '/', hash: link.hash }"
            custom
          >
            <a
              :href="href"
              @click="navigate($event); closeMenu()"
            >
              {{ t(link.fr, link.en) }}
            </a>
          </RouterLink>
        </nav>

        <div class="header-actions">
          <template v-if="session?.account.value?.role === 'CLIENT'">
            <!-- US-11: a Client can always go back to their requests -->
            <RouterLink
              class="account-link client-link"
              :to="{ name: 'client-requests' }"
              data-test="my-requests-link"
              @click="closeMenu()"
            >
              {{ translate('myRequests.title') }}
            </RouterLink>
            <RouterLink
              class="account-link client-link appointments-link"
              :to="{ name: 'client-dashboard' }"
              @click="closeMenu()"
            >
              {{ translate('myAppointments.title') }}
            </RouterLink>
          </template>
          <a v-else class="header-phone" :href="site.phoneHref">
            {{ site.phone }}
          </a>

          <button
            v-if="signedIn"
            type="button"
            class="account-link sign-out"
            data-test="site-sign-out"
            :disabled="signingOut"
            :aria-busy="signingOut"
            @click="signOut"
          >
            {{ translate('owner.signOut') }}
          </button>
          <RouterLink
            v-else-if="site.accountPath"
            class="account-link"
            :to="site.accountPath"
            data-test="site-account"
            @click="closeMenu()"
          >
            {{ t('Mon espace', 'My account') }}
          </RouterLink>

          <RouterLink
            class="button quote-link"
            :to="site.quotePath"
            @click="closeMenu()"
          >
            {{ t('Demander une soumission', 'Request a quote') }}
          </RouterLink>
        </div>

        <div class="mobile-contact">
          <p>{{ t('Nous joindre', 'Contact us') }}</p>
          <a :href="site.phoneHref">{{ site.phone }}</a>
          <a :href="site.emailHref">{{ site.email }}</a>

          <a
            :href="site.instagramHref"
            target="_blank"
            rel="noopener noreferrer"
          >
            {{ site.instagram }}
          </a>
        </div>
      </div>

      <div class="header-controls">
        <button
          class="language-button"
          type="button"
          :aria-label="t('Changer de langue', 'Change language')"
          :lang="isFrench ? 'en' : 'fr'"
          :data-test="isFrench ? 'language-en' : 'language-fr'"
          @click="toggleLanguage"
        >
          {{ isFrench ? 'EN' : 'FR' }}
        </button>

        <button
          ref="menuButton"
          class="menu-button"
          type="button"
          aria-controls="site-navigation-panel"
          :aria-expanded="menuOpen"
          @click="toggleMenu"
        >
          {{
            menuOpen
              ? t('Fermer', 'Close')
              : t('Menu', 'Menu')
          }}
        </button>
      </div>
    </div>
    <p v-if="signedIn && signOutFailed" class="sign-out-error" role="alert">
      {{ translate('owner.signOutError') }}
    </p>
  </header>
</template>

<style scoped>
.site-header {
  position: relative;
  z-index: 20;
  background: white;
}

.top-bar {
  background: var(--color-brand);
  color: white;
  font-size: 14px;
  line-height: 1.5;
}

.top-bar a {
  white-space: nowrap;
}

.top-bar img {
  display: inline-block; /* base.css makes images block */
  margin-right: 6px;
  vertical-align: -2px;
}

.top-bar-inner,
.top-contact,
.main-bar,
.header-panel,
.header-actions,
.header-controls {
  display: flex;
  align-items: center;
}

.top-bar-inner {
  min-height: 37px;
  justify-content: space-between;
  gap: 20px;
  padding-block: 8px;
}

.top-contact {
  gap: 20px;
}

.top-bar a {
  color: white;
  text-decoration: none;
}

.main-bar {
  min-height: 76px;
  gap: 20px;
}

.brand {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 10px;
  color: var(--color-navy);
  text-decoration: none;
}

.brand img {
  flex-shrink: 0;
  object-fit: contain;
}

.brand-copy {
  display: grid;
  gap: 2px;
}

.brand-name {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.25;
}

.brand-subtitle {
  color: var(--color-text-muted);
  font-size: 14px;
}

.header-panel {
  flex: 1;
  justify-content: space-between;
  gap: 16px;
}

nav,
.header-actions,
.header-controls {
  gap: 12px;
}

nav {
  display: flex;
  align-items: center;
}

nav a,
.header-phone,
.account-link {
  color: var(--color-navy);
  font-size: 16px;
  font-weight: 600;
  text-decoration: none;
}

nav a {
  padding-block: 12px;
}

nav a:hover,
.header-phone:hover,
.account-link:hover {
  color: var(--color-focus);
}

.header-phone,
.account-link {
  white-space: nowrap;
}

.sign-out {
  min-height: 44px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--color-heading);
  cursor: pointer;
  text-align: left;
}

.sign-out:hover:not(:disabled) {
  background: var(--color-background-mute);
  color: var(--color-heading);
}

.sign-out:disabled {
  cursor: wait;
}

.sign-out-error {
  color: var(--color-error);
  background: var(--color-error-background);
  padding: 10px;
  text-align: center;
}

.client-link.router-link-active {
  text-decoration: underline;
  text-underline-offset: 5px;
  text-decoration-color: var(--color-gold);
  text-decoration-thickness: 2px;
}

.quote-link {
  min-height: 44px;
  padding: 10px 14px;
  font-size: 14px;
  white-space: nowrap;
}

.language-button,
.menu-button {
  min-width: 44px;
  min-height: 44px;
  padding: 8px 12px;
  border: 1px solid var(--color-border-hover);
  border-radius: 999px;
  background: white;
  color: var(--color-navy);
  font-size: 14px;
}

.language-button:hover,
.menu-button:hover {
  background: var(--color-pale);
  color: var(--color-navy);
}

.menu-button,
.mobile-phone,
.mobile-home,
.mobile-contact {
  display: none;
}

@media (max-width: 1250px) {
  .main-bar {
    gap: 14px;
  }

  .header-phone,
  .brand-subtitle {
    display: none;
  }

  nav,
  .header-actions {
    gap: 10px;
  }
}

@media (min-width: 1025px) and (max-width: 1365px) {
  .main-bar:has(.appointments-link) {
    width: calc(100% - 40px);
    gap: 10px;
  }

  .main-bar:has(.appointments-link) nav a,
  .client-link,
  .sign-out {
    font-size: 14px;
  }

  /* US-11: two Client links in the header: they and the quote button may go on two lines */
  .client-link {
    width: min-content;
    line-height: 1.2;
    white-space: normal;
  }

  .main-bar:has(.client-link) .quote-link {
    white-space: normal;
  }
}

@media (max-width: 1024px) {
  .service-area,
  .top-email {
    display: none;
  }

  .mobile-phone,
  .menu-button {
    display: inline-flex;
  }

  .top-bar-inner {
    justify-content: center;
  }

  .main-bar {
    justify-content: space-between;
    min-height: 72px;
  }

  .header-controls {
    gap: 8px;
  }

  .brand-name {
    font-size: 13px;
  }

  .brand img {
    width: 34px;
    height: 34px;
  }

  .header-panel {
    position: absolute;
    top: 100%;
    left: 0;
    right: 0;
    display: none;
    max-height: calc(100dvh - 109px);
    overflow-y: auto;
    padding: 16px 20px 28px;
    border-top: 1px solid var(--color-border);
    border-bottom: 1px solid var(--color-border);
    background: white;
    box-shadow: 0 16px 24px rgb(20 47 67 / 8%);
  }

  .header-panel.is-open {
    display: block;
  }

  nav {
    display: grid;
    gap: 0;
  }

  nav > a {
    border-bottom: 1px solid var(--color-border);
  }

  nav a {
    display: flex;
    min-height: 52px;
    align-items: center;
    justify-content: space-between;
    font-size: 16px;
  }

  .mobile-home {
    display: flex;
  }

  .header-actions {
    display: grid;
    gap: 12px;
    margin-top: 12px;
  }

  .account-link {
    justify-content: flex-start;
    min-height: 44px;
  }

  .quote-link {
    width: 100%;
    min-height: 48px;
  }

  .mobile-contact {
    display: grid;
    gap: 12px;
    margin-top: 28px;
    font-size: 14px;
  }

  .mobile-contact p {
    color: var(--color-text-muted);
  }

  .mobile-contact a {
    width: fit-content;
    text-decoration: none;
  }
}

@media (max-width: 380px) {
  .brand-name {
    max-width: 110px;
    font-size: 12px;
  }

  .language-button,
  .menu-button {
    padding-inline: 10px;
  }
}
</style>
