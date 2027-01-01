<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { SubcontractorAvailability } from '@/types/subcontractorAvailability'
import { formatAvailabilityDay } from '@/utils/formatAvailability'
import { installationWindow } from '@/utils/formatInstallationTime'

const props = defineProps<{ availabilities: SubcontractorAvailability[]; timeZone?: string }>()
defineSlots<{
  actions?: (props: { availability: SubcontractorAvailability; day: string; hours: string }) => unknown
}>()

const { locale } = useI18n()

function day(availability: SubcontractorAvailability) {
  return formatAvailabilityDay(availability.startsAt, locale.value, props.timeZone)
}

function hours(availability: SubcontractorAvailability) {
  return installationWindow(availability.startsAt, availability.endsAt, locale.value, props.timeZone)
}
</script>

<template>
  <ul class="availability-list">
    <li
      v-for="availability in availabilities"
      :key="availability.id"
      class="owner-card"
      data-test="availability-item"
    >
      <p class="availability-day">
        <time :datetime="availability.startsAt">{{ day(availability) }}</time>
      </p>
      <p>{{ hours(availability) }}</p>
      <slot name="actions" :availability="availability" :day="day(availability)" :hours="hours(availability)" />
    </li>
  </ul>
</template>

<style scoped>
.availability-list {
  display: grid;
  gap: var(--space-12);
  margin: 0;
  padding: 0;
  list-style: none;
}

.availability-list li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  align-items: center;
  gap: var(--space-12);
}

.availability-day {
  color: var(--color-heading);
  font-weight: 600;
}

@media (max-width: 700px) {
  .availability-list li {
    grid-template-columns: 1fr;
  }

  .availability-list :slotted(.owner-button) {
    justify-self: stretch;
  }
}
</style>
