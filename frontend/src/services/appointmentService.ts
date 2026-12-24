import { getJson, postJson } from '@/services/api'

export interface InstallationSlot {
  startsAt: string
  endsAt: string
}

export interface InstallationBooking extends InstallationSlot {
  type: 'INSTALLATION'
  status: 'SCHEDULED'
  appointmentId: number
  serviceAddress: {
    street: string
    city: string
    province: string
    postalCode: string
  }
}

export interface InstallationCalendar {
  today: string
  timeZone: string
  canSchedule: boolean
  labourHours: number | null
  slots: InstallationSlot[]
  booked: InstallationBooking | null
}

export interface ClientInstallation {
  quoteId: number
  street: string
  city: string
  startsAt: string | null
  endsAt: string | null
}

export interface AppointmentDashboard {
  timeZone: string
  upcoming: ClientInstallation[]
  toSchedule: ClientInstallation[]
  past: ClientInstallation[]
}

export function getMyAppointments(token: string, language: string) {
  return getJson<AppointmentDashboard>('/api/client/appointments', language, token)
}

function installationPath(quoteId: number) {
  return `/api/client/quotes/${quoteId}/installation`
}

export function loadCalendar(quoteId: number, date: string, token: string, language: string) {
  const query = date ? '?date=' + encodeURIComponent(date) : ''
  return getJson<InstallationCalendar>(installationPath(quoteId) + query, language, token)
}

export function scheduleInstallation(quoteId: number, startsAt: string, token: string, language: string) {
  return postJson<InstallationBooking>(installationPath(quoteId), { startsAt }, language, token)
}
