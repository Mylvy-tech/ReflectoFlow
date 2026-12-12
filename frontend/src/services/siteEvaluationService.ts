import { getJson, postJson, putJson } from '@/services/api'
import type { NewQuoteRequest } from '@/types/newQuoteRequest'
import type {
  AssignableSubcontractor,
  AssignedSiteEvaluation,
  ScheduledSiteEvaluation,
  SiteEvaluationAssignment,
} from '@/types/siteEvaluation'

const newQuoteRequestsPath = '/api/owner/quote-requests/new'
const subcontractorsPath = '/api/owner/subcontractors'
const scheduledPath = '/api/owner/site-evaluations'

export function getNewQuoteRequest(
  quoteRequestId: string,
  token: string,
  language: string,
): Promise<NewQuoteRequest> {
  return getJson<NewQuoteRequest>(`${newQuoteRequestsPath}/${encodeURIComponent(quoteRequestId)}`, language, token)
}

export function listAssignableSubcontractors(
  token: string,
  language: string,
): Promise<AssignableSubcontractor[]> {
  return getJson<AssignableSubcontractor[]>(subcontractorsPath, language, token)
}

export function assignSiteEvaluation(
  quoteRequestId: string,
  assignment: SiteEvaluationAssignment,
  token: string,
  language: string,
): Promise<AssignedSiteEvaluation> {
  const path = `/api/owner/quote-requests/${encodeURIComponent(quoteRequestId)}/site-evaluation`
  return postJson<AssignedSiteEvaluation>(path, assignment, language, token)
}

export function listScheduledSiteEvaluations(token: string, language: string): Promise<ScheduledSiteEvaluation[]> {
  return getJson<ScheduledSiteEvaluation[]>(scheduledPath, language, token)
}

export function getScheduledSiteEvaluation(
  siteEvaluationId: number,
  token: string,
  language: string,
): Promise<ScheduledSiteEvaluation> {
  return getJson<ScheduledSiteEvaluation>(`${scheduledPath}/${siteEvaluationId}`, language, token)
}

export function changeSiteEvaluation(
  siteEvaluationId: number,
  assignment: SiteEvaluationAssignment,
  token: string,
  language: string,
): Promise<AssignedSiteEvaluation> {
  return putJson<AssignedSiteEvaluation>(`${scheduledPath}/${siteEvaluationId}`, assignment, language, token)
}
