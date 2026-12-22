import { createHash } from 'node:crypto'
import { query } from './database'
import { setQuoteRequestStatus } from './quote-request-database'

export interface SavedSiteEvaluation {
  subcontractor_id: number
  starts_at: Date
  ends_at: Date
}

export async function insertActiveSubcontractor(fullName: string, email: string): Promise<number> {
  const [row] = await query<{ id: number }>(
    `INSERT INTO subcontractors (full_name, email, phone, active, clerk_user_id, invitation_status)
     VALUES ($1, $2, '5145550100', TRUE, $3, 'FAILED')
     RETURNING id`,
    [fullName, email, 'user_' + createHash('sha256').update(email).digest('hex').slice(0, 32)],
  )
  if (!row) throw new Error('The Subcontractor was not saved.')
  return row.id
}

export async function linkedSubcontractor(fullName: string, email: string, clerkUserId: string): Promise<number> {
  const [row] = await query<{ id: number }>(
    `INSERT INTO subcontractors (full_name, email, phone, active, clerk_user_id, invitation_status)
     VALUES ($1, $2, '5145550100', TRUE, $3, 'FAILED')
     ON CONFLICT (clerk_user_id) DO UPDATE SET active = TRUE
     RETURNING id`,
    [fullName, email, clerkUserId],
  )
  if (!row) throw new Error('The linked Subcontractor was not saved.')
  return row.id
}

export async function insertSiteEvaluation(
  quoteRequestId: string,
  subcontractorId: number,
  startsAt: Date,
  endsAt: Date,
): Promise<number> {
  const [row] = await query<{ id: number }>(
    `INSERT INTO site_evaluations (quote_request_id, subcontractor_id, starts_at, ends_at, assigned_at)
     SELECT id, $2, $3, $4, NOW() FROM quote_requests WHERE quote_request_id = $1
     RETURNING id`,
    [quoteRequestId, subcontractorId, startsAt.toISOString(), endsAt.toISOString()],
  )
  if (!row) throw new Error('The site evaluation was not saved.')
  return row.id
}

export async function scheduleSiteEvaluation(
  quoteRequestId: string,
  subcontractorId: number,
  startsAt: Date,
  endsAt: Date,
): Promise<number> {
  const id = await insertSiteEvaluation(quoteRequestId, subcontractorId, startsAt, endsAt)
  await setQuoteRequestStatus(quoteRequestId, 'EVALUATION_SCHEDULED')
  return id
}

export function findNotifications(subcontractorId: number, siteEvaluationId: number) {
  return query<{ kind: string, read_at: Date | null }>(
    `SELECT kind, read_at FROM subcontractor_notifications
     WHERE subcontractor_id = $1 AND site_evaluation_id = $2 ORDER BY id`,
    [subcontractorId, siteEvaluationId],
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

export async function deleteSiteEvaluationData(quoteRequestEmails: string[], subcontractorEmails: string[]): Promise<void> {
  await query(
    `DELETE FROM subcontractor_notifications
     WHERE site_evaluation_id IN (
       SELECT e.id FROM site_evaluations e JOIN quote_requests q ON q.id = e.quote_request_id WHERE q.email = ANY($1))
        OR subcontractor_id IN (SELECT id FROM subcontractors WHERE email = ANY($2))`,
    [quoteRequestEmails, subcontractorEmails],
  )
  // US-18: the installation job of an accepted quote goes first, because it points to the quote
  await query(
    `DELETE FROM projects WHERE quote_request_id IN (SELECT id FROM quote_requests WHERE email = ANY($1))`,
    [quoteRequestEmails],
  )
  await query(
    `DELETE FROM quotes
     WHERE site_evaluation_id IN (
       SELECT e.id FROM site_evaluations e JOIN quote_requests q ON q.id = e.quote_request_id WHERE q.email = ANY($1)
       UNION
       SELECT e.id FROM site_evaluations e JOIN subcontractors s ON s.id = e.subcontractor_id WHERE s.email = ANY($2)
     )`,
    [quoteRequestEmails, subcontractorEmails],
  )
  await query(
    `DELETE FROM site_evaluations
     WHERE quote_request_id IN (SELECT id FROM quote_requests WHERE email = ANY($1))
        OR subcontractor_id IN (SELECT id FROM subcontractors WHERE email = ANY($2))`,
    [quoteRequestEmails, subcontractorEmails],
  )
  await query('DELETE FROM quote_requests WHERE email = ANY($1)', [quoteRequestEmails])
  await query('DELETE FROM subcontractors WHERE email = ANY($1)', [subcontractorEmails])
}