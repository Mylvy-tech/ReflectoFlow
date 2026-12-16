<!--
  US-66: the shared layout of every form page (it is in the Definition of Done).
  On a computer: the page title, then the form on a centered white card of at most
  720 px, on the light grey page background. On a phone: the card takes the full width.

  <FormPage>
    <template #heading> page title (h1) and intro </template>
    the form
  </FormPage>
-->
<template>
  <div class="form-page" data-test="form-page">
    <div class="form-page-column">
      <div v-if="$slots.heading" class="form-page-heading">
        <slot name="heading" />
      </div>

      <div class="form-page-card" data-test="form-page-card">
        <slot />
      </div>
    </div>
  </div>
</template>

<style scoped>
.form-page {
  padding: 48px 24px 64px;
  background: var(--color-form-page);
}

.form-page-column {
  display: grid;
  gap: 24px;
  width: min(100%, 720px);
  margin-inline: auto;
}

.form-page-card {
  min-width: 0;
  padding: 32px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
  box-shadow: 0 1px 3px rgb(20 47 67 / 8%);
}

/* Phone: the card uses the whole width, so every field keeps as much room as possible */
@media (max-width: 600px) {
  .form-page {
    padding: 24px 0 40px;
  }

  .form-page-heading {
    padding-inline: 16px;
  }

  .form-page-card {
    padding: 24px 16px;
    border-inline: 0;
    border-radius: 0;
  }
}
</style>
