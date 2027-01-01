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

export async function getScheduledProjects(token: string, language: string) {
  const projects = await getJson<ProjectSummary[]>('/api/projects?status=SCHEDULED', language, token)
  return projects.filter(project => project.status === 'SCHEDULED')
}

export function getProjectDetails(projectId: string, scheduled: boolean, token: string, language: string) {
  const query = scheduled ? '?status=SCHEDULED' : ''
  return getJson<ProjectDetails>('/api/projects/' + encodeURIComponent(projectId) + query, language, token)
}

export function getProjectQuote(projectId: string, token: string, language: string): Promise<QuoteBreakdownData> {
  return getJson<QuoteBreakdownData>('/api/projects/' + encodeURIComponent(projectId) + '/quote', language, token)
}
