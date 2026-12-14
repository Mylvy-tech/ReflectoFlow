<script setup lang="ts">
// US-63 (RFS-87): the public home page, built from the Figma "FR / Desktop / Home"
// and "FR / Mobile / Home" frames. All texts are in fr.json / en.json under "home".
import { RouterLink } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { site } from '@/content/landing'

const { t } = useI18n()

// Paths are bound with :src so the compiler keeps them as public URLs.
const heroPhoto = '/images/home/townhouse.webp'
const aboutPhoto = '/images/home/window.webp'

// The photos stay here (not in the translations): they are the same in both languages.
// Same order as home.services.items in fr.json / en.json.
const servicePhotos = [
  '/images/home/mirror-film.webp',
  '/images/home/solar-film.webp',
  '/images/home/uv-film.webp',
  '/images/home/privacy-film.webp',
  '/images/home/security-film.webp',
  '/images/home/decorative-film.webp',
]

// Same order as home.projects.items. The first 3 are the tall row in Figma.
const projectPhotos = [
  '/images/home/townhouse.webp',
  '/images/home/barber-shop.webp',
  '/images/home/solar-film.webp',
  '/images/home/window.webp',
  '/images/home/mirror-film.webp',
  '/images/home/double-doors.webp',
  '/images/home/glass-door.webp',
]

// Counts of the lists in the translations, so the template can loop over them.
const goalCount = 6
const aboutCount = 3
const benefitCount = 4
const stepCount = 4
const faqCount = 5
</script>

<template>
  <main id="main-content" class="home" tabindex="-1">
    <!-- Hero -->
    <section class="hero" aria-labelledby="hero-title">
      <div class="container hero-grid">
        <div class="hero-content">
          <p class="badge">{{ t('home.hero.badge') }}</p>

          <h1 id="hero-title">{{ t('home.hero.title') }}</h1>

          <p class="hero-description">{{ t('home.hero.description') }}</p>

          <div class="hero-actions">
            <RouterLink
              class="action action--gold"
              :to="site.quotePath"
              data-test="home-request-quote"
            >
              {{ t('home.hero.requestQuote') }}
            </RouterLink>

            <a class="action action--outline" href="#projects">
              {{ t('home.hero.seeProjects') }}
            </a>
          </div>

          <ul class="chips">
            <li v-for="index in 3" :key="index">
              {{ t(`home.hero.assurances.${index - 1}`) }}
            </li>
          </ul>
        </div>

        <div class="photo hero-photo">
          <img
            :src="heroPhoto"
            :alt="t('home.hero.imageAlt')"
            width="560"
            height="520"
            fetchpriority="high"
          />
        </div>
      </div>
    </section>

    <!-- About -->
    <section id="about" class="section section--white" aria-labelledby="about-title">
      <div class="container about-grid">
        <div class="photo about-photo">
          <img
            :src="aboutPhoto"
            :alt="t('home.about.imageAlt')"
            width="520"
            height="440"
            loading="lazy"
          />
        </div>

        <div class="about-content">
          <p class="eyebrow">{{ t('home.about.eyebrow') }}</p>
          <h2 id="about-title">{{ t('home.about.title') }}</h2>
          <p class="muted">{{ t('home.about.description') }}</p>

          <div v-for="index in aboutCount" :key="index" class="fact">
            <h3>{{ t(`home.about.items.${index - 1}.title`) }}</h3>
            <p class="muted">{{ t(`home.about.items.${index - 1}.description`) }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- Goals: each goal opens the quote request form -->
    <section class="section" aria-labelledby="goals-title">
      <div class="container">
        <div class="heading">
          <p class="eyebrow">{{ t('home.goals.eyebrow') }}</p>
          <h2 id="goals-title">{{ t('home.goals.title') }}</h2>
          <p class="muted">{{ t('home.goals.description') }}</p>
        </div>

        <div class="grid grid--3">
          <RouterLink
            v-for="index in goalCount"
            :key="index"
            class="goal-card"
            :to="site.quotePath"
          >
            <h3>{{ t(`home.goals.items.${index - 1}.title`) }}</h3>
            <p class="muted">{{ t(`home.goals.items.${index - 1}.description`) }}</p>
          </RouterLink>
        </div>
      </div>
    </section>

    <!-- Services (AC 1): each film with a picture and a short description -->
    <section id="services" class="section section--white" aria-labelledby="services-title">
      <div class="container">
        <div class="heading">
          <p class="eyebrow">{{ t('home.services.eyebrow') }}</p>
          <h2 id="services-title">{{ t('home.services.title') }}</h2>
          <p class="muted">{{ t('home.services.description') }}</p>
        </div>

        <ul class="grid grid--3 service-list">
          <li
            v-for="(photo, index) in servicePhotos"
            :key="photo"
            class="service-card"
            data-test="home-service"
          >
            <div class="photo service-photo">
              <img
                :src="photo"
                :alt="t(`home.services.items.${index}.title`)"
                width="400"
                height="220"
                loading="lazy"
              />
            </div>

            <div class="service-content">
              <h3>{{ t(`home.services.items.${index}.title`) }}</h3>
              <p class="muted">{{ t(`home.services.items.${index}.description`) }}</p>

              <RouterLink class="action action--quiet" :to="site.quotePath">
                {{ t('home.services.more') }}
                <span aria-hidden="true">→</span>
              </RouterLink>
            </div>
          </li>
        </ul>
      </div>
    </section>

    <!-- Benefits -->
    <div class="benefits">
      <div class="container grid grid--4">
        <div v-for="index in benefitCount" :key="index" class="benefit">
          <h3>{{ t(`home.benefits.${index - 1}.title`) }}</h3>
          <p>{{ t(`home.benefits.${index - 1}.description`) }}</p>
        </div>
      </div>
    </div>

    <!-- Process -->
    <section class="section section--white" aria-labelledby="process-title">
      <div class="container">
        <div class="heading">
          <p class="eyebrow">{{ t('home.process.eyebrow') }}</p>
          <h2 id="process-title">{{ t('home.process.title') }}</h2>
        </div>

        <ol class="grid grid--4 steps">
          <li v-for="index in stepCount" :key="index" class="step">
            <span class="step-number" aria-hidden="true">{{ index }}</span>
            <h3>{{ t(`home.process.items.${index - 1}.title`) }}</h3>
            <p class="muted">{{ t(`home.process.items.${index - 1}.description`) }}</p>
          </li>
        </ol>
      </div>
    </section>

    <!-- Projects -->
    <section id="projects" class="section" aria-labelledby="projects-title">
      <div class="container">
        <div class="projects-heading">
          <div class="heading">
            <p class="eyebrow">{{ t('home.projects.eyebrow') }}</p>
            <h2 id="projects-title">{{ t('home.projects.title') }}</h2>
            <p class="muted">{{ t('home.projects.description') }}</p>
          </div>

          <a
            class="action action--outline"
            :href="site.instagramHref"
            target="_blank"
            rel="noopener noreferrer"
          >
            {{ t('home.projects.all') }}
          </a>
        </div>

        <ul class="projects">
          <li
            v-for="(photo, index) in projectPhotos"
            :key="photo + index"
            class="project"
            :class="{ 'project--tall': index < 3 }"
          >
            <div class="photo project-photo">
              <img
                :src="photo"
                :alt="t(`home.projects.items.${index}`)"
                loading="lazy"
              />
            </div>
            <span class="project-tag">{{ t(`home.projects.items.${index}`) }}</span>
          </li>
        </ul>
      </div>
    </section>

    <!-- FAQ (AC 3: phone and email in the text) -->
    <section id="faq" class="section section--white" aria-labelledby="faq-title">
      <div class="container faq-grid">
        <div class="faq-intro">
          <p class="eyebrow">{{ t('home.faq.eyebrow') }}</p>
          <h2 id="faq-title">{{ t('home.faq.title') }}</h2>
          <p class="muted">{{ t('home.faq.description') }}</p>
        </div>

        <dl class="questions">
          <div v-for="index in faqCount" :key="index" class="question">
            <dt>{{ t(`home.faq.items.${index - 1}.question`) }}</dt>
            <dd class="muted">{{ t(`home.faq.items.${index - 1}.answer`) }}</dd>
          </div>
        </dl>
      </div>
    </section>

    <!-- Call to action (AC 2) -->
    <section class="cta" aria-labelledby="cta-title">
      <div class="container cta-grid">
        <div>
          <h2 id="cta-title">{{ t('home.cta.title') }}</h2>
          <p>{{ t('home.cta.description') }}</p>
        </div>

        <RouterLink class="button cta-button" :to="site.quotePath">
          {{ t('home.hero.requestQuote') }}
        </RouterLink>
      </div>
    </section>
  </main>
</template>

<style scoped>
/* Sizes and colours come from the Figma frames (desktop 1440 px, mobile 390 px). */
.home {
  outline: none;
}

.section {
  padding-block: 96px;
}

.section--white {
  background: var(--color-surface);
}

h1 {
  color: var(--color-text-inverse);
  font-size: 56px;
  font-weight: 800;
  line-height: 1.1;
  letter-spacing: -1.12px;
  white-space: pre-line; /* the title has 3 lines in Figma */
}

h2 {
  font-size: var(--font-size-h1);
  line-height: 1.15;
  letter-spacing: -0.6px;
}

h3 {
  font-size: var(--font-size-h3);
  line-height: 1.25;
  letter-spacing: -0.1px;
}

.eyebrow {
  color: var(--color-text-muted);
  font-size: var(--font-size-label);
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: 0.028px;
}

.muted {
  color: var(--color-text-muted);
}

.heading {
  display: grid;
  gap: 12px;
  max-width: 720px;
  margin-bottom: 40px;
}

.grid {
  display: grid;
  gap: 24px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.grid--3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.grid--4 {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

/* Buttons (Figma RF / Primary, Secondary, Quiet): 48 px, 8 px radius */
.action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 48px;
  padding: 12px 20px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  color: var(--color-text);
  font-weight: 600;
  line-height: 1.2;
  text-align: center;
  text-decoration: none;
}

.action--gold {
  background: var(--color-gold);
}

.action--gold:hover {
  background: #d6bb88;
  color: var(--color-text);
}

.action--outline {
  border-color: var(--color-border-hover);
  background: var(--color-surface);
}

.action--quiet {
  width: 240px;
  max-width: 100%;
  background: var(--color-surface);
}

.action--outline:hover,
.action--quiet:hover {
  background: var(--color-pale);
  color: var(--color-text);
}

/* Hero: grey band (Figma rf-color-primary #2f3337) */
.hero {
  padding-block: 96px;
  background: var(--color-brand);
  color: var(--color-text-inverse);
}

.hero-grid {
  display: flex;
  align-items: center;
  gap: 56px;
}

.hero-content {
  display: grid;
  flex: 1;
  gap: 24px;
  justify-items: start;
}

.badge {
  padding: 4px 12px;
  border-radius: var(--radius-pill);
  background: var(--color-pale);
  color: var(--color-text);
  font-size: var(--font-size-label);
  font-weight: 600;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding-block: 8px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.chips li {
  padding: 8px 14px;
  border: 1px solid rgb(255 255 255 / 30%);
  border-radius: var(--radius-pill);
  background: rgb(255 255 255 / 10%);
  font-size: var(--font-size-small);
}

/* Figma crops each photo: 121.95 % wide, moved 10.98 % left, so the
   carousel arrows on the sides of the supplied photos are hidden. */
.photo {
  overflow: hidden;
}

.photo img {
  display: block;
  width: 121.95%;
  max-width: none;
  height: 100%;
  margin-left: -10.98%;
  object-fit: cover;
}

.hero-photo {
  width: 560px;
  max-width: 100%;
  height: 520px;
  flex-shrink: 0;
  border-radius: var(--radius-record);
  box-shadow: 0 8px 24px rgb(20 33 61 / 8%);
}

/* About */
.about-grid {
  display: flex;
  align-items: center;
  gap: 64px;
}

.about-photo {
  width: 520px;
  height: 440px;
  flex-shrink: 0;
  border-radius: var(--radius-record);
}

.about-content {
  display: grid;
  gap: 20px;
}

.fact {
  padding-left: 16px;
  border-left: 2px solid var(--color-gold);
}

.fact h3 {
  font-size: var(--font-size-body);
  font-weight: 600;
  line-height: 1.55;
  letter-spacing: 0;
}

/* Goals */
.goal-card {
  display: grid;
  gap: 8px;
  padding: 24px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-record);
  background: var(--color-surface);
  color: var(--color-text);
  text-decoration: none;
}

.goal-card:hover {
  border-color: var(--color-border-hover);
  color: var(--color-text);
}

/* Services */
.service-card {
  overflow: hidden;
  border-radius: var(--radius-record);
  background: var(--color-background);
}

.service-photo {
  height: 220px;
}

.service-content {
  display: grid;
  gap: 8px;
  padding: 24px;
}

/* Benefits: grey band */
.benefits {
  padding-block: 64px;
  background: var(--color-brand);
  color: var(--color-text-inverse);
}

.benefits .grid {
  gap: 32px;
}

.benefit {
  display: grid;
  gap: 8px;
  padding-left: 20px;
  border-left: 2px solid var(--color-gold);
}

.benefit h3 {
  color: var(--color-text-inverse);
}

.benefit p {
  font-size: var(--font-size-small);
  line-height: 1.5;
}

/* Process */
.step {
  display: grid;
  gap: 12px;
  align-content: start;
  padding: 24px;
  border-radius: var(--radius-record);
  background: var(--color-background);
}

.step-number {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: var(--radius-pill);
  background: var(--color-gold);
  font-weight: 600;
}

/* Projects: a row of 3 tall photos, then a row of 4 */
.projects-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 32px;
}

.projects-heading .heading {
  margin-bottom: 0;
}

.projects {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 24px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.project {
  position: relative;
  grid-column: span 3;
  height: 280px;
  overflow: hidden;
  border-radius: var(--radius-record);
}

.project--tall {
  grid-column: span 4;
  height: 340px;
}

.project-photo {
  height: 100%;
}

.project-tag {
  position: absolute;
  bottom: 12px;
  left: 12px;
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  font-size: var(--font-size-small);
}

/* FAQ */
.faq-grid {
  display: flex;
  align-items: flex-start;
  gap: 64px;
}

.faq-intro {
  display: grid;
  flex: 0 0 400px;
  gap: 16px;
}

.questions {
  flex: 1;
  margin: 0;
}

.question {
  display: grid;
  gap: 8px;
  padding-block: 20px;
  border-bottom: 1px solid var(--color-border);
}

.question dt {
  font-size: var(--font-size-h3);
  font-weight: 700;
  line-height: 1.25;
}

.question dd {
  margin: 0;
}

/* Call to action: gold band */
.cta {
  padding-block: 64px;
  background: var(--color-gold);
}

.cta-grid {
  display: flex;
  align-items: center;
  gap: 32px;
}

.cta-grid > div {
  display: grid;
  flex: 1;
  gap: 8px;
}

.cta-button {
  flex-shrink: 0;
}

/* Tablet */
@media (max-width: 1024px) {
  .hero-grid,
  .about-grid,
  .faq-grid,
  .cta-grid {
    flex-direction: column;
    align-items: stretch;
  }

  .hero-photo,
  .about-photo {
    width: 100%;
  }

  .faq-intro {
    flex-basis: auto;
  }

  .grid--4 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

/* Phone (Figma 390 px): one column, 20 px sides */
@media (max-width: 700px) {
  .section {
    padding-block: 53px;
  }

  .hero {
    padding-block: 53px;
  }

  h1 {
    font-size: 40px;
  }

  h2 {
    font-size: var(--font-size-h1-mobile);
  }

  .hero-actions,
  .hero-actions .action,
  .projects-heading .action,
  .cta-button,
  .action--quiet {
    width: 100%;
  }

  .hero-photo {
    height: 300px;
  }

  .about-photo {
    height: 240px;
  }

  .grid--3,
  .grid--4 {
    grid-template-columns: 1fr;
  }

  .service-photo {
    height: 200px;
  }

  .benefits {
    padding-block: 35px;
  }

  .benefits .grid {
    gap: 24px;
  }

  .projects-heading {
    flex-direction: column;
    align-items: stretch;
  }

  .projects {
    grid-template-columns: 1fr;
  }

  .project,
  .project--tall {
    grid-column: auto;
    height: 220px;
  }

  .cta {
    padding-block: 35px;
  }
}
</style>
