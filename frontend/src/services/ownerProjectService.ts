import { getJson } from '@/services/api'
import type { QuoteBreakdownData } from '@/types/subcontractorWork'

export interface ProjectSummary {
  projectId: number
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

export function getProjectQuote(projectId: string, token: string, language: string): Promise<QuoteBreakdownData> {
  return getJson<QuoteBreakdownData>('/api/projects/' + encodeURIComponent(projectId) + '/quote', language, token)
}
