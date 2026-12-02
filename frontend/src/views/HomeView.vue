<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useLandingContent } from '@/content/landing'

const { content, site, text } = useLandingContent()

type Service = (typeof content.services.items)[number]

const serviceDialog = ref<HTMLDialogElement | null>(null)
const selectedService = ref<Service | null>(null)

async function openService(service: Service) {
  selectedService.value = service
  await nextTick()
  serviceDialog.value?.showModal()
}

function closeService() {
  serviceDialog.value?.close()
}
</script>

<template>
  <main id="main-content" class="landing-page" tabindex="-1">
    <!-- Hero -->
    <section class="hero" aria-labelledby="hero-title">
      <div class="container hero-grid">
        <div class="hero-content">
          <p class="hero-badge">
            {{ text(content.hero.badge) }}
          </p>

          <h1 id="hero-title">
            {{ text(content.hero.title) }}
          </h1>

          <p class="hero-description">
            {{ text(content.hero.description) }}
          </p>

          <div class="hero-actions">
            <RouterLink
              class="button button--gold"
              :to="site.quotePath"
            >
              {{ text(content.nav.requestLong) }}
            </RouterLink>

            <a class="button button--outline" href="#projects">
              {{ text(content.hero.projects) }}
            </a>
          </div>

          <ul class="assurances">
            <li
              v-for="(item, index) in content.hero.assurances"
              :key="index"
            >
              {{ text(item) }}
            </li>
          </ul>
        </div>

        <img
          class="hero-photo"
          src="/images/townhouse.png"
          :alt="text(content.hero.imageAlt)"
          width="560"
          height="520"
          fetchpriority="high"
        />
      </div>
    </section>

    <!-- About -->
    <section
      id="about"
      class="section section--white"
      aria-labelledby="about-title"
    >
      <div class="container about-grid">
        <img
          class="about-photo"
          src="/images/window.png"
          :alt="text(content.about.imageAlt)"
          width="520"
          height="440"
          loading="lazy"
        />

        <div>
          <p class="eyebrow">
            {{ text(content.about.eyebrow) }}
          </p>

          <h2 id="about-title" class="section-title">
            {{ text(content.about.title) }}
          </h2>

          <p class="section-description">
            {{ text(content.about.description) }}
          </p>

          <div class="about-points">
            <div
              v-for="(item, index) in content.about.items"
              :key="index"
              class="about-point"
            >
              <h3>{{ text(item.title) }}</h3>
              <p>{{ text(item.description) }}</p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Goals -->
    <section
      class="section"
      aria-labelledby="goals-title"
    >
      <div class="container">
        <div class="section-heading">
          <p class="eyebrow">
            {{ text(content.goals.eyebrow) }}
          </p>

          <h2 id="goals-title" class="section-title">
            {{ text(content.goals.title) }}
          </h2>

          <p class="section-description">
            {{ text(content.goals.description) }}
          </p>
        </div>

        <div class="goals-grid">
          <article
            v-for="(goal, index) in content.goals.items"
            :key="index"
            class="goal-card"
          >
            <h3>{{ text(goal.title) }}</h3>
            <p>{{ text(goal.description) }}</p>
          </article>
        </div>
      </div>
    </section>

    <!-- Services -->
    <section
      id="services"
      class="section section--white"
      aria-labelledby="services-title"
    >
      <div class="container">
        <div class="section-heading">
          <p class="eyebrow">
            {{ text(content.services.eyebrow) }}
          </p>

          <h2 id="services-title" class="section-title">
            {{ text(content.services.title) }}
          </h2>

          <p class="section-description">
            {{ text(content.services.description) }}
          </p>
        </div>

        <div class="services-grid">
          <article
            v-for="service in content.services.items"
            :id="`service-${service.id}`"
            :key="service.id"
            class="service-card"
          >
            <img
              :src="service.image"
              :alt="text(service.title)"
              width="400"
              height="240"
              loading="lazy"
            />

            <div class="service-card-body">
              <h3>{{ text(service.title) }}</h3>
              <p>{{ text(service.description) }}</p>

              <button
                type="button"
                class="service-more"
                :aria-label="`${text(content.services.more)} — ${text(service.title)}`"
                @click="openService(service)"
              >
                {{ text(content.services.more) }}
                <span aria-hidden="true">→</span>
              </button>
            </div>
          </article>
        </div>
      </div>
    </section>

    <!-- Benefits -->
    <section
      class="benefits-band"
      :aria-label="text(content.goals.title)"
    >
      <div class="container benefits-grid">
        <div
          v-for="(benefit, index) in content.benefits"
          :key="index"
          class="benefit"
        >
          <h3>{{ text(benefit.title) }}</h3>
          <p>{{ text(benefit.description) }}</p>
        </div>
      </div>
    </section>

    <!-- Process -->
    <section
      class="section section--white"
      aria-labelledby="process-title"
    >
      <div class="container">
        <div class="section-heading">
          <p class="eyebrow">
            {{ text(content.process.eyebrow) }}
          </p>

          <h2 id="process-title" class="section-title">
            {{ text(content.process.title) }}
          </h2>
        </div>

        <ol class="process-grid">
          <li
            v-for="(step, index) in content.process.items"
            :key="index"
            class="process-card"
          >
            <span class="step-number" aria-hidden="true">
              {{ index + 1 }}
            </span>

            <h3>{{ text(step.title) }}</h3>
            <p>{{ text(step.description) }}</p>
          </li>
        </ol>
      </div>
    </section>

    <!-- Projects -->
    <section
      id="projects"
      class="section"
      aria-labelledby="projects-title"
    >
      <div class="container">
        <div class="projects-heading">
          <div class="section-heading">
            <p class="eyebrow">
              {{ text(content.projects.eyebrow) }}
            </p>

            <h2 id="projects-title" class="section-title">
              {{ text(content.projects.title) }}
            </h2>

            <p class="section-description">
              {{ text(content.projects.description) }}
            </p>
          </div>

          <a
            class="button button--outline"
            href="#projects-gallery"
          >
            {{ text(content.projects.all) }}
          </a>
        </div>

        <div id="projects-gallery" class="projects-grid">
          <figure
            v-for="(project, index) in content.projects.items"
            :key="index"
            class="project"
          >
            <img
              :src="project.image"
              :alt="text(project.caption)"
              width="500"
              height="400"
              loading="lazy"
            />

            <figcaption>
              {{ text(project.caption) }}
            </figcaption>
          </figure>
        </div>
      </div>
    </section>

    <!-- FAQ -->
    <section
      id="faq"
      class="section section--white"
      aria-labelledby="faq-title"
    >
      <div class="container faq-grid">
        <div>
          <p class="eyebrow">
            {{ text(content.faq.eyebrow) }}
          </p>

          <h2 id="faq-title" class="section-title">
            {{ text(content.faq.title) }}
          </h2>

          <p class="section-description">
            {{ text(content.faq.description) }}
          </p>
        </div>

        <div class="faq-items">
          <article
            v-for="(item, index) in content.faq.items"
            :key="index"
            class="faq-item"
          >
            <h3>{{ text(item.question) }}</h3>
            <p>{{ text(item.answer) }}</p>
          </article>
        </div>
      </div>
    </section>

    <!-- Final call to action -->
    <section class="cta-band" aria-labelledby="cta-title">
      <div class="container cta-inner">
        <div>
          <h2 id="cta-title" class="section-title">
            {{ text(content.cta.title) }}
          </h2>

          <p>{{ text(content.cta.description) }}</p>
        </div>

        <RouterLink class="button" :to="site.quotePath">
          {{ text(content.nav.requestLong) }}
        </RouterLink>
      </div>
    </section>

    <!-- Service details -->
    <dialog
      ref="serviceDialog"
      class="service-dialog"
      aria-labelledby="service-dialog-title"
      @close="selectedService = null"
    >
      <template v-if="selectedService">
        <div class="dialog-heading">
          <h2 id="service-dialog-title">
            {{ text(selectedService.title) }}
          </h2>

          <button
            type="button"
            class="dialog-close"
            @click="closeService"
          >
            {{ text(content.nav.close) }}
          </button>
        </div>

        <img
          :src="selectedService.image"
          :alt="text(selectedService.title)"
          width="600"
          height="300"
        />

        <p>{{ text(selectedService.description) }}</p>

        <RouterLink class="button" :to="site.quotePath">
          {{ text(content.nav.requestLong) }}
        </RouterLink>
      </template>
    </dialog>
  </main>
</template>

<style scoped>
.landing-page {
  background: var(--color-cream);
}

.section {
  padding-block: 96px;
  scroll-margin-top: 24px;
}

.section--white {
  background: white;
}

.section-heading {
  margin-bottom: 40px;
}

.eyebrow {
  margin-bottom: 12px;
  color: var(--color-text-muted);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: 0.08em;
}

.section-title {
  font-size: clamp(30px, 3vw, 40px);
  font-weight: 700;
  line-height: 1.15;
  letter-spacing: -0.035em;
}

.section-description {
  margin-top: 16px;
  color: var(--color-text-muted);
}

h3 {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.25;
}

.hero {
  padding-block: 96px;
  background: var(--color-navy);
  color: white;
}

.hero-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  align-items: center;
  gap: 56px;
}

.hero-content {
  min-width: 0;
}

.hero-badge {
  display: inline-block;
  margin-bottom: 24px;
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--color-pale);
  color: var(--color-navy);
  font-size: 14px;
  font-weight: 600;
}

.hero h1 {
  color: white;
  font-size: clamp(36px, 4vw, 56px);
  font-weight: 800;
  line-height: 1.1;
  letter-spacing: -0.04em;
  white-space: pre-line;
}

.hero-description {
  max-width: 640px;
  margin-top: 24px;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
}

.hero-actions .button--outline {
  border-color: white;
}

.hero-photo {
  width: 100%;
  height: 520px;
  border-radius: 12px;
  object-fit: cover;
  object-position: center;
}

.assurances {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 28px 0 0;
  padding: 0;
  list-style: none;
}

.assurances li {
  padding: 7px 12px;
  border: 1px solid rgb(255 255 255 / 30%);
  border-radius: 999px;
  background: rgb(255 255 255 / 7%);
  font-size: 14px;
}

.about-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.2fr);
  align-items: center;
  gap: 64px;
}

.about-photo {
  width: 100%;
  height: 440px;
  border-radius: 12px;
  object-fit: cover;
}

.about-points {
  display: grid;
  gap: 20px;
  margin-top: 24px;
}

.about-point {
  padding-left: 16px;
  border-left: 3px solid var(--color-gold);
}

.about-point h3 {
  font-size: 16px;
  font-weight: 600;
}

.about-point p {
  margin-top: 5px;
  color: var(--color-text-muted);
}

.goals-grid,
.services-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
}

.goal-card {
  padding: 24px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: white;
}

.goal-card p {
  margin-top: 8px;
  color: var(--color-text-muted);
}

.service-card {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: white;
  scroll-margin-top: 24px;
}

.service-card > img {
  width: 100%;
  height: 220px;
  object-fit: cover;
}

.service-card-body {
  display: flex;
  height: calc(100% - 220px);
  flex-direction: column;
  align-items: flex-start;
  padding: 24px;
}

.service-card-body > p {
  flex: 1;
  margin-top: 12px;
  color: var(--color-text-muted);
}

.service-more {
  justify-content: flex-start;
  min-height: 44px;
  margin-top: 16px;
  padding: 8px 0;
  border: 0;
  background: transparent;
  color: var(--color-navy);
}

.service-more:hover {
  background: transparent;
  color: var(--color-focus);
}

.benefits-band {
  padding-block: 64px;
  background: var(--color-navy);
  color: white;
}

.benefits-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 32px;
}

.benefit {
  padding-left: 20px;
  border-left: 2px solid var(--color-gold);
}

.benefit h3 {
  color: white;
}

.benefit p {
  margin-top: 8px;
  font-size: 14px;
}

.process-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 24px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.process-card {
  padding: 24px;
  border-radius: 8px;
  background: var(--color-cream);
}

.step-number {
  display: inline-grid;
  width: 36px;
  height: 36px;
  margin-bottom: 16px;
  place-items: center;
  border-radius: 50%;
  background: var(--color-gold);
  color: var(--color-navy);
  font-weight: 600;
}

.process-card p {
  margin-top: 12px;
  color: var(--color-text-muted);
}

.projects-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 32px;
}

.projects-heading .section-heading {
  margin-bottom: 0;
}

.projects-heading > .button {
  flex-shrink: 0;
}

.projects-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 24px;
  scroll-margin-top: 24px;
}

.project {
  position: relative;
  grid-column: span 3;
  height: 280px;
  overflow: hidden;
  margin: 0;
  border-radius: 12px;
  background: var(--color-pale);
}

.project:nth-child(-n + 3) {
  grid-column: span 4;
  height: 340px;
}

.project img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.project figcaption {
  position: absolute;
  right: 12px;
  bottom: 12px;
  left: 12px;
  width: fit-content;
  max-width: calc(100% - 24px);
  padding: 6px 10px;
  border-radius: 999px;
  background: white;
  color: var(--color-navy);
  font-size: 12px;
  line-height: 1.4;
}

.faq-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.8fr) minmax(0, 1.6fr);
  gap: 64px;
}

.faq-item {
  padding-block: 20px;
  border-bottom: 1px solid var(--color-border);
}

.faq-item:first-child {
  padding-top: 0;
}

.faq-item h3 {
  font-size: 18px;
}

.faq-item p {
  margin-top: 10px;
  color: var(--color-text-muted);
}

.cta-band {
  padding-block: 64px;
  background: var(--color-gold);
}

.cta-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
}

.cta-inner p {
  margin-top: 12px;
}

.cta-inner > .button {
  flex-shrink: 0;
}

.service-dialog {
  width: min(640px, calc(100% - 32px));
  max-height: calc(100dvh - 48px);
  padding: 28px;
  overflow-y: auto;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: white;
  color: var(--color-navy);
}

.service-dialog::backdrop {
  background: rgb(20 47 67 / 65%);
}

.dialog-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 20px;
}

.dialog-heading h2 {
  font-size: 26px;
}

.dialog-close {
  min-height: 44px;
  padding: 8px 12px;
  border-color: var(--color-border);
  background: white;
  color: var(--color-navy);
  font-size: 14px;
}

.service-dialog img {
  width: 100%;
  height: 260px;
  border-radius: 8px;
  object-fit: cover;
}

.service-dialog > p {
  margin-block: 24px;
  color: var(--color-text-muted);
}

@media (max-width: 1024px) {
  .hero-grid,
  .about-grid {
    gap: 32px;
  }

  .hero-photo {
    height: 460px;
  }

  .goals-grid,
  .services-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .process-grid,
  .benefits-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .faq-grid {
    gap: 32px;
  }

  .cta-inner {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (max-width: 700px) {
  .section,
  .hero {
    padding-block: 53px;
  }

  .section-heading {
    margin-bottom: 24px;
  }

  .hero-grid,
  .about-grid,
  .goals-grid,
  .services-grid,
  .process-grid,
  .benefits-grid,
  .faq-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 24px;
  }

  .hero h1 {
    font-size: 40px;
  }

  .hero-photo {
    height: 360px;
  }

  .hero-actions {
    flex-direction: column;
  }

  .hero-actions .button {
    width: 100%;
  }

  .hero-badge {
    font-size: 12px;
  }

  .about-photo {
    height: 320px;
  }

  .benefits-band,
  .cta-band {
    padding-block: 35px;
  }

  .projects-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .projects-heading > .button {
    width: 100%;
  }

  .projects-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
  }

  .project,
  .project:nth-child(-n + 3) {
    grid-column: auto;
    height: 260px;
  }

  .cta-inner > .button {
    width: 100%;
  }
}
</style>
