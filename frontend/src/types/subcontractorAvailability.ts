export interface SubcontractorAvailability {
  id: number
  startsAt: string
  endsAt: string
}

export interface SubcontractorAvailabilities {
  timeZone: string
  availabilities: SubcontractorAvailability[]
}

export interface AvailabilityDraft {
  date: string
  startTime: string
  endTime: string
}

export type AvailabilityField = keyof AvailabilityDraft
export type AvailabilityFieldErrors = Partial<Record<AvailabilityField, string>>
