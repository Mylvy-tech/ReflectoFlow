<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { site } from '@/content/landing'

withDefaults(defineProps<{ ownerWorkspace?: boolean, workspaceHome?: string, showContact?: boolean }>(), {
  workspaceHome: 'owner-dashboard',
})

const { locale } = useI18n({ useScope: 'global' })

const isFrench = computed(() =>
  locale.value.toLowerCase().startsWith('fr'),
)

const t = (fr: string, en: string) => (isFrench.value ? fr : en)
</script>

<template>
  <footer id="contact" class="site-footer" :class="{ 'owner-footer': ownerWorkspace, 'owner-footer--with-contact': ownerWorkspace && showContact }">
    <div class="container">
      <div class="footer-grid">
        <div class="footer-brand">
          <RouterLink to="/" class="footer-brand-name">
            {{ site.name }}
          </RouterLink>

          <p v-if="!ownerWorkspace || showContact">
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

          <span v-if="ownerWorkspace">{{ t('Services', 'Services') }}</span>
          <RouterLink v-else :to="{ path: '/', hash: '#services' }">
            {{ t('Services', 'Services') }}
          </RouterLink>

          <RouterLink :to="site.quotePath">
            {{ t('Demander une soumission', 'Request a quote') }}
          </RouterLink>

          <RouterLink
            v-if="ownerWorkspace || site.accountPath"
            :to="ownerWorkspace ? { name: workspaceHome } : site.accountPath!"
          >
            {{ t('Mon espace', 'My account') }}
          </RouterLink>

          <span v-else class="pending-account">
            {{ t('Mon espace', 'My account') }}
          </span>
        </nav>

        <div v-if="!ownerWorkspace || showContact" class="footer-contact">
          <h2>{{ t('Nous joindre', showContact ? 'Contact' : 'Contact us') }}</h2>

          <a :href="site.phoneHref">{{ site.phone }}</a>
          <a :href="site.emailHref">{{ site.email }}</a>
        </div>
      </div>
    </div>
  </footer>
</template>

<style scoped>
.site-footer {
  padding: 40px 0 48px;
  background: var(--color-brand);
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

.owner-footer {
  min-height: 320px;
  padding: 40px var(--owner-gutter) 32px;
  background: var(--color-brand);
}

.owner-footer .footer-grid {
  grid-template-columns: minmax(0, 390px) minmax(0, 300px);
  gap: var(--space-32);
}

.owner-footer--with-contact .footer-grid {
  grid-template-columns: minmax(0, 390px) minmax(0, 300px) minmax(0, 1fr);
}

.owner-footer--with-contact .footer-brand p {
  margin-top: var(--space-8);
}

.owner-footer--with-contact .footer-contact {
  gap: var(--space-8);
}

.owner-footer nav {
  gap: var(--space-4);
}

.owner-footer nav > :is(a, span) {
  display: flex;
  min-height: 44px;
  align-items: center;
}

.owner-footer h2 {
  line-height: 1.55;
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

@media (max-width: 700px) {
  .owner-footer {
    min-height: 0;
    padding-block: var(--space-24);
  }

  .owner-footer .footer-grid {
    grid-template-columns: 1fr;
    gap: var(--space-16);
  }
}
</style>
