import { postJson } from '@/services/api'
import type { SavedSubcontractor, SubcontractorContact } from '@/types/subcontractor'

export function createSubcontractor(
  contact: SubcontractorContact,
  token: string,
  language: string,
): Promise<SavedSubcontractor> {
  return postJson<SavedSubcontractor>('/api/subcontractors', contact, language, token)
}
