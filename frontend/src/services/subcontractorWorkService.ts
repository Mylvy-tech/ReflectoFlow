
import { getJson, postJson } from '@/services/api'
import type { AssignedWork, WorkNotification } from '@/types/subcontractorWork'

const myPath = '/api/subcontractors/me'

export function listMyWork(token: string, language: string): Promise<AssignedWork[]> {
  return getJson<AssignedWork[]>(`${myPath}/work`, language, token)
}

export function listMyCompletedWork(
  token: string,
  language: string,
): Promise<AssignedWork[]> {
  return getJson<AssignedWork[]>(`${myPath}/work?status=COMPLETED`, language, token)
}

export function getAssignedSiteEvaluation(
  siteEvaluationId: number,
  token: string,
  language: string,
): Promise<AssignedWork> {
  return getJson<AssignedWork>(`/api/site-evaluations/${siteEvaluationId}`, language, token)
}

export function listMyNotifications(
  token: string,
  language: string,
): Promise<WorkNotification[]> {
  return getJson<WorkNotification[]>(`${myPath}/notifications`, language, token)
}

export function dismissNotification(
  notificationId: number,
  token: string,
  language: string,
): Promise<void> {
  return postJson<void>(`${myPath}/notifications/${notificationId}/read`, {}, language, token)
}
