import { query } from './database'

export interface SavedSiteEvaluation {
  subcontractor_id: number
  starts_at: Date
  ends_at: Date
}

export async function insertActiveSubcontractor(fullName: string, email: string): Promise<number> {
  const [row] = await query<{ id: number }>(
    `INSERT INTO subcontractors (full_name, email, phone, active, invitation_status)
     VALUES ($1, $2, '5145550100', TRUE, 'FAILED')
     RETURNING id`,
    [fullName, email],
  )
  if (!row) throw new Error('The Subcontractor was not saved.')
  return row.id
}

export async function insertSiteEvaluation(
  quoteRequestId: string,
  subcontractorId: number,
  startsAt: Date,
  endsAt: Date,
): Promise<void> {
  await query(
    `INSERT INTO site_evaluations (quote_request_id, subcontractor_id, starts_at, ends_at, assigned_at)
     SELECT id, $2, $3, $4, NOW() FROM quote_requests WHERE quote_request_id = $1`,
    [quoteRequestId, subcontractorId, startsAt.toISOString(), endsAt.toISOString()],
  )
}

export function findSiteEvaluations(quoteRequestId: string): Promise<SavedSiteEvaluation[]> {
  return query<SavedSiteEvaluation>(
    `SELECT e.subcontractor_id, e.starts_at, e.ends_at
     FROM site_evaluations e JOIN quote_requests q ON q.id = e.quote_request_id
     WHERE q.quote_request_id = $1`,
    [quoteRequestId],
  )
}

export async function findQuoteRequestStatus(quoteRequestId: string): Promise<string | undefined> {
  const [row] = await query<{ status: string }>(
    'SELECT status FROM quote_requests WHERE quote_request_id = $1',
    [quoteRequestId],
  )
  return row?.status
}

// Site evaluations point to the request and the Subcontractor, so they are deleted first
export async function deleteSiteEvaluationData(quoteRequestEmails: string[], subcontractorEmails: string[]): Promise<void> {
  await query(
    `DELETE FROM site_evaluations
     WHERE quote_request_id IN (SELECT id FROM quote_requests WHERE email = ANY($1))
        OR subcontractor_id IN (SELECT id FROM subcontractors WHERE email = ANY($2))`,
    [quoteRequestEmails, subcontractorEmails],
  )
  await query('DELETE FROM quote_requests WHERE email = ANY($1)', [quoteRequestEmails])
  await query('DELETE FROM subcontractors WHERE email = ANY($1)', [subcontractorEmails])
}
