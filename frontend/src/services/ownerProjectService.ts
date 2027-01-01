import { getJson } from '@/services/api'
import type { InstallationSlot } from '@/services/appointmentService'
import type { QuoteBreakdownData } from '@/types/quote'

interface ProjectBase {
  projectId: number
  clientName: string
  serviceAddress: {
    street: string
    city: string
    province: string
    postalCode: string
  }
}

interface CreatedProject extends ProjectBase {
  status: 'CREATED'
  quoteReference: string
}

export interface ScheduledProject extends ProjectBase, InstallationSlot {
  status: 'SCHEDULED'
  scheduledDate: string
  timeZone: string
}

export type ProjectSummary = CreatedProject | ScheduledProject
export type ProjectDetails = CreatedProject | (ScheduledProject & { windowCount: number, filmTypes: string[] })

export interface AvailableSubcontractor {
  id: number
  fullName: string
}

export function getProjectsAwaitingScheduling(token: string, language: string) {
  return getJson<CreatedProject[]>('/api/projects?status=CREATED', language, token)
}

export function getScheduledProjects(token: string, language: string) {
  return getJson<ScheduledProject[]>('/api/projects?status=SCHEDULED', language, token)
}

export function getProjectDetails(projectId: string, token: string, language: string) {
  return getJson<ProjectDetails>('/api/projects/' + encodeURIComponent(projectId), language, token)
}

export function getProjectQuote(projectId: string, token: string, language: string): Promise<QuoteBreakdownData> {
  return getJson<QuoteBreakdownData>('/api/projects/' + encodeURIComponent(projectId) + '/quote', language, token)
}

export function getAvailableSubcontractors(projectId: number, token: string, language: string) {
  const path = '/api/projects/' + encodeURIComponent(projectId) + '/available-subcontractors'
  return getJson<AvailableSubcontractor[]>(path, language, token)
}
