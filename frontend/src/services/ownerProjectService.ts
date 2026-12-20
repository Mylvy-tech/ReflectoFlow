import { getJson } from '@/services/api'

export interface ProjectSummary {
  projectId: string
  projectReference: string
  quoteReference: string
  clientName: string
  serviceAddress: {
    street: string
    city: string
    province: string
    postalCode: string
  }
  status: 'CREATED'
}

export function getProjectsAwaitingScheduling(token: string, language: string): Promise<ProjectSummary[]> {
  return getJson<ProjectSummary[]>('/api/projects?status=CREATED', language, token)
}

export function getProjectAwaitingScheduling(projectId: string, token: string, language: string): Promise<ProjectSummary> {
  return getJson<ProjectSummary>('/api/projects/' + encodeURIComponent(projectId), language, token)
}
