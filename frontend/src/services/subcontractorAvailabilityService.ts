import { deleteJson, getJson, postJson } from '@/services/api'
import type {
  AvailabilityDraft,
  SubcontractorAvailabilities,
  SubcontractorAvailability,
} from '@/types/subcontractorAvailability'

const myPath = '/api/subcontractors/me/availabilities'

export function listMyAvailabilities(
  token: string,
  language: string,
): Promise<SubcontractorAvailabilities> {
  return getJson<SubcontractorAvailabilities>(myPath, language, token)
}

export function addAvailability(
  draft: AvailabilityDraft,
  token: string,
  language: string,
): Promise<SubcontractorAvailability> {
  return postJson<SubcontractorAvailability>(myPath, draft, language, token)
}

export function removeAvailability(
  availabilityId: number,
  token: string,
  language: string,
): Promise<void> {
  return deleteJson(`${myPath}/${availabilityId}`, language, token)
}

export function listSubcontractorAvailabilities(
  subcontractorId: number,
  token: string,
  language: string,
): Promise<SubcontractorAvailabilities> {
  const path = `/api/subcontractors/${subcontractorId}/availabilities`
  return getJson<SubcontractorAvailabilities>(path, language, token)
}
