<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { site } from '@/content/landing'

const { locale } = useI18n({ useScope: 'global' })

const isFrench = computed(() =>
  locale.value.toLowerCase().startsWith('fr'),
)

const t = (fr: string, en: string) => (isFrench.value ? fr : en)
</script>

<template>
  <footer id="contact" class="site-footer">
    <div class="container">
      <div class="footer-grid">
        <div class="footer-brand">
          <RouterLink to="/" class="footer-brand-name">
            {{ site.name }}
          </RouterLink>

          <p>
            {{
              t(
                'Montréal • Résidentiel et commercial',
                'Montréal • Residential and commercial',
              )
            }}
          </p>
        </div>

        <nav :aria-label="t('Navigation', 'Navigation')">
          <h2>{{ t('Navigation', 'Navigation') }}</h2>

          <RouterLink :to="{ path: '/', hash: '#services' }">
            {{ t('Services', 'Services') }}
          </RouterLink>

          <RouterLink :to="site.quotePath">
            {{ t('Demander une soumission', 'Request a quote') }}
          </RouterLink>

          <RouterLink
            v-if="site.accountPath"
            :to="site.accountPath"
          >
            {{ t('Mon espace', 'My account') }}
          </RouterLink>

          <span v-else class="pending-account">
            {{ t('Mon espace', 'My account') }}
          </span>
        </nav>

        <div class="footer-contact">
          <h2>{{ t('Nous joindre', 'Contact us') }}</h2>

          <a :href="site.phoneHref">{{ site.phone }}</a>
          <a :href="site.emailHref">{{ site.email }}</a>
        </div>
      </div>

      <p
        v-if="site.showPrototypeNotice"
        class="prototype-notice"
      >
        {{
          t(
            'Prototype de cours • aucune demande réelle envoyée',
            'Course prototype • no real requests sent',
          )
        }}
      </p>
    </div>
  </footer>
</template>

<style scoped>
.site-footer {
  padding: 40px 0 48px;
  background: var(--color-navy);
  color: white;
  scroll-margin-top: 24px;
}

.footer-grid {
  display: grid;
  grid-template-columns: 1.3fr 1fr 1fr;
  gap: 64px;
  padding-bottom: 32px;
}

.footer-brand-name {
  font-size: 16px;
  font-weight: 600;
}

.footer-brand p {
  margin-top: 12px;
  font-size: 14px;
}

nav,
.footer-contact {
  display: grid;
  align-content: start;
  gap: 16px;
}

h2 {
  color: white;
  font-size: 16px;
  font-weight: 600;
  line-height: 1.4;
}

a,
.pending-account {
  width: fit-content;
  color: white;
  text-decoration: none;
  overflow-wrap: anywhere;
}

a:hover {
  color: var(--color-gold);
}

.pending-account {
  opacity: 0.7;
}

.prototype-notice {
  padding-top: 20px;
  border-top: 1px solid rgb(255 255 255 / 35%);
  font-size: 14px;
}

@media (max-width: 700px) {
  .site-footer {
    padding-block: 32px;
  }

  .footer-grid {
    grid-template-columns: 1fr;
    gap: 32px;
  }
}
</style>
