<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, useRoute } from 'vue-router'
import { site } from '@/content/landing'

const route = useRoute()
const { locale } = useI18n({ useScope: 'global' })

const menuOpen = ref(false)
const menuButton = ref<HTMLButtonElement | null>(null)
const servicesMenu = ref<HTMLDetailsElement | null>(null)
const panel = ref<HTMLElement | null>(null)

const isFrench = computed(() =>
  locale.value.toLowerCase().startsWith('fr'),
)

const t = (fr: string, en: string) => (isFrench.value ? fr : en)

const links = computed(() => [
  { hash: '#projects', label: t('Réalisations', 'Projects') },
  { hash: '#about', label: t('À propos', 'About') },
  { hash: '#faq', label: t('FAQ', 'FAQ') },
  { hash: '#contact', label: t('Contact', 'Contact') },
])

const services = computed(() => [
  { id: 'mirror', label: t('Pellicule miroir', 'Mirror film') },
  { id: 'solar', label: t('Pellicule solaire', 'Solar film') },
  { id: 'uv', label: t('Pellicule anti-UV', 'Anti-UV film') },
  { id: 'privacy', label: t('Pellicule d’intimité', 'Privacy film') },
  { id: 'security', label: t('Pellicule de sécurité', 'Security film') },
  { id: 'decorative', label: t('Pellicule décorative', 'Decorative film') },
])

function closeMenu(returnFocus = false) {
  menuOpen.value = false

  if (servicesMenu.value) {
    servicesMenu.value.open = false
  }

  if (returnFocus) {
    menuButton.value?.focus()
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

function toggleLanguage() {
  locale.value = isFrench.value ? 'en' : 'fr'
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
          {{
            t(
              'Montréal et Rive-Sud · Service mobile à domicile · Soumission gratuite',
              'Montréal and South Shore · Mobile on-site service · Free quote',
            )
          }}
        </p>

        <a class="mobile-phone" :href="site.phoneHref">
          {{ site.phone }}
        </a>

        <div class="top-contact">
          <a class="top-email" :href="site.emailHref">
            {{ site.email }}
          </a>

          <a
            :href="site.instagramHref"
            target="_blank"
            rel="noopener noreferrer"
          >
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
          src="/images/logo-mark.png"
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

          <details ref="servicesMenu" class="services-menu">
            <summary>
              {{ t('Services', 'Services') }}
              <span aria-hidden="true">⌄</span>
            </summary>

            <div class="services-dropdown">
              <RouterLink
                v-for="service in services"
                :key="service.id"
                :to="{
                  path: '/',
                  hash: `#service-${service.id}`,
                }"
                @click="closeMenu()"
              >
                {{ service.label }}
              </RouterLink>
            </div>
          </details>

          <RouterLink
            v-for="link in links"
            :key="link.hash"
            :to="{ path: '/', hash: link.hash }"
            @click="closeMenu()"
          >
            {{ link.label }}
          </RouterLink>
        </nav>

        <div class="header-actions">
          <a class="header-phone" :href="site.phoneHref">
            {{ site.phone }}
          </a>

          <RouterLink
            v-if="site.accountPath"
            class="account-link"
            :to="site.accountPath"
            @click="closeMenu()"
          >
            {{ t('Mon espace', 'My account') }}
          </RouterLink>

          <button
            v-else
            class="account-link account-pending"
            type="button"
            disabled
          >
            {{ t('Mon espace', 'My account') }}
          </button>

          <RouterLink
            class="button quote-link"
            :to="site.quotePath"
            @click="closeMenu()"
          >
            {{ t('Soumission gratuite', 'Free quote') }}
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
          @click="menuOpen = !menuOpen"
        >
          {{
            menuOpen
              ? t('Fermer', 'Close')
              : t('Menu', 'Menu')
          }}
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.site-header {
  position: relative;
  z-index: 20;
  background: white;
}

.top-bar {
  background: var(--color-navy);
  color: white;
  font-size: 12px;
  line-height: 1.5;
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
  font-size: 14px;
  font-weight: 600;
  line-height: 1.25;
}

.brand-subtitle {
  color: var(--color-text-muted);
  font-size: 12px;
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
nav summary,
.header-phone,
.account-link {
  color: var(--color-navy);
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
}

nav a,
nav summary {
  padding-block: 12px;
}

nav a:hover,
.header-phone:hover,
.account-link:hover {
  color: var(--color-focus);
}

.services-menu {
  position: relative;
}

.services-menu summary {
  display: flex;
  align-items: center;
  gap: 6px;
  list-style: none;
  cursor: pointer;
}

.services-menu summary::-webkit-details-marker {
  display: none;
}

.services-dropdown {
  position: absolute;
  top: 100%;
  left: 0;
  display: grid;
  width: 260px;
  padding: 8px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: white;
  box-shadow: 0 12px 32px rgb(20 47 67 / 12%);
}

.services-dropdown a {
  padding: 10px 12px;
  border-radius: 6px;
}

.services-dropdown a:hover {
  background: var(--color-cream);
}

.header-phone,
.account-link {
  white-space: nowrap;
}

.account-pending,
.account-pending:disabled {
  min-height: 44px;
  padding: 8px 0;
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  font-size: 14px;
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

  nav > a,
  nav > .services-menu {
    border-bottom: 1px solid var(--color-border);
  }

  nav a,
  nav summary {
    display: flex;
    min-height: 52px;
    align-items: center;
    justify-content: space-between;
    font-size: 16px;
  }

  .mobile-home {
    display: flex;
  }

  .services-dropdown {
    position: static;
    width: 100%;
    padding: 0 0 12px 12px;
    border: 0;
    box-shadow: none;
  }

  .services-dropdown a {
    min-height: 44px;
    font-size: 14px;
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

