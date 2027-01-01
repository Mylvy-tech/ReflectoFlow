import { query } from './database'

export interface SavedAvailability {
  id: number
  starts_at: Date
  ends_at: Date
}

export function findAvailabilities(subcontractorId: number, from: Date, to: Date): Promise<SavedAvailability[]> {
  return query<SavedAvailability>(
    `SELECT id, starts_at, ends_at
       FROM subcontractor_availabilities
      WHERE subcontractor_id = $1 AND starts_at >= $2 AND starts_at < $3`,
    [subcontractorId, from, to],
  )
}

export async function deleteAvailabilities(subcontractorId: number, from: Date, to: Date): Promise<void> {
  await query(
    'DELETE FROM subcontractor_availabilities WHERE subcontractor_id = $1 AND starts_at >= $2 AND starts_at < $3',
    [subcontractorId, from, to],
  )
}
