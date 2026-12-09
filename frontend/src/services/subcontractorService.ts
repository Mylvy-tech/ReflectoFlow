import { getJson, postJson } from '@/services/api'
import type { SavedSubcontractor, SubcontractorContact } from '@/types/subcontractor'

const subcontractorsPath = '/api/subcontractors'

export function createSubcontractor(
  contact: SubcontractorContact,
  token: string,
  language: string,
): Promise<SavedSubcontractor> {
  return postJson<SavedSubcontractor>(subcontractorsPath, contact, language, token)
}

export function getSubcontractor(
  id: number,
  token: string,
  language: string,
): Promise<SavedSubcontractor> {
  return getJson<SavedSubcontractor>(`${subcontractorsPath}/${id}`, language, token)
}

export function listInvitationsToRetry(
  token: string,
  language: string,
): Promise<SavedSubcontractor[]> {
  const path = `${subcontractorsPath}/invitations/to-retry`
  return getJson<SavedSubcontractor[]>(path, language, token)
}

export function retrySubcontractorInvitation(
  id: number,
  token: string,
  language: string,
): Promise<SavedSubcontractor> {
  const path = `${subcontractorsPath}/${id}/invitation/retry`
  return postJson<SavedSubcontractor>(path, {}, language, token)
}

export function linkSubcontractorAccount(token: string, language: string): Promise<unknown> {
  return postJson(`${subcontractorsPath}/me/account-link`, {}, language, token)
}
