import { createHash, randomUUID } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { Client, escapeIdentifier, escapeLiteral } from 'pg'
import { testSubcontractor } from '../data/accountDetails'

try {
  process.loadEnvFile(fileURLToPath(new URL('../../../../.env', import.meta.url)))
} catch {
  // No .env file: the environment must have the values
}

export interface SavedQuoteRequest {
  quote_request_id: string
  status: string
  phone: string
  street: string
  city: string
  province: string
  postal_code: string
  project_type: string
  requested_window_count: number
}

export interface SavedSubcontractor {
  id: number
  email: string
  full_name: string
  phone: string
  active: boolean
  clerk_user_id: string | null
  clerk_invitation_id: string | null
  invitation_status: 'PENDING' | 'SENT' | 'FAILED'
}

function requireEnv(name: string): string {
  const value = process.env[name]
  if (!value) {
    throw new Error(`${name} is missing. Put it in the .env file at the repo root, or in the environment.`)
  }
  return value
}

// Opens a connection, runs the query, and always closes the connection
export async function query<T extends object>(sql: string, values: unknown[]): Promise<T[]> {
  const client = new Client({
    host: process.env.POSTGRES_HOST ?? '127.0.0.1',
    port: Number(process.env.POSTGRES_PORT ?? 5432),
    database: process.env.POSTGRES_DB ?? 'reflectoflow',
    user: process.env.POSTGRES_USER ?? 'reflectoflow',
    password: requireEnv('POSTGRES_PASSWORD'),
  })

  await client.connect()
  try {
    const result = await client.query<T>(sql, values)
    return result.rows
  } finally {
    await client.end()
  }
}

export function findQuoteRequests(email: string): Promise<SavedQuoteRequest[]> {
  return query<SavedQuoteRequest>(
    `SELECT quote_request_id, status, phone, street, city, province, postal_code, project_type, requested_window_count
       FROM quote_requests
      WHERE email = $1`,
    [email],
  )
}

export async function deleteQuoteRequests(emails: string[]): Promise<void> {
  for (const email of emails) {
    await query('DELETE FROM quote_requests WHERE email = $1', [email])
  }
}

export function findSubcontractors(email: string): Promise<SavedSubcontractor[]> {
  return query<SavedSubcontractor>(
    `SELECT id, email, full_name, phone, active, clerk_user_id,
            clerk_invitation_id, invitation_status
       FROM subcontractors
      WHERE email = $1`,
    [email],
  )
}

export async function deleteSubcontractor(email: string): Promise<void> {
  await query('DELETE FROM subcontractors WHERE email = $1', [email])
}

export async function preventSubcontractorDeletion(email: string): Promise<() => Promise<void>> {
  const ruleName = escapeIdentifier(`prevent_deletion_${randomUUID().replaceAll('-', '')}`)
  await query(
    `CREATE RULE ${ruleName} AS ON DELETE TO subcontractors
     WHERE OLD.email = ${escapeLiteral(email)} DO INSTEAD NOTHING`,
    [],
  )
  return async () => {
    await query(`DROP RULE ${ruleName} ON subcontractors`, [])
  }
}

export async function rejectSubcontractorAtCommit(email: string): Promise<() => Promise<void>> {
  const name = escapeIdentifier(`reject_subcontractor_${randomUUID().replaceAll('-', '')}`)
  await query(
    `CREATE FUNCTION ${name}() RETURNS trigger LANGUAGE plpgsql AS $$
       BEGIN
         RAISE EXCEPTION 'Test-only failure at commit';
       END;
     $$;
     CREATE CONSTRAINT TRIGGER ${name}
       AFTER INSERT ON subcontractors DEFERRABLE INITIALLY DEFERRED
       FOR EACH ROW WHEN (NEW.email = ${escapeLiteral(email)}) EXECUTE FUNCTION ${name}()`,
    [],
  )
  return async () => {
    await query(`DROP TRIGGER ${name} ON subcontractors; DROP FUNCTION ${name}()`, [])
  }
}

export async function insertInactiveSubcontractor(email: string): Promise<void> {
  await query(
    `INSERT INTO subcontractors (full_name, email, phone, active, invitation_status)
     VALUES ($1, $2, $3, FALSE, 'FAILED')`,
    [testSubcontractor.fullName, email, testSubcontractor.phone],
  )
}

// US-27. Must hash exactly like the app (TrackingTokenService.hash): SHA-256 of the token
// text in UTF-8, written as 64 lowercase hex characters.
export function hashToken(token: string): string {
  return createHash('sha256').update(token, 'utf8').digest('hex')
}

// Only the hash is in the database, so a test cannot read the token the app emailed.
// Instead, it adds its own link with a token it knows.
export async function insertTrackingLink(quoteRequestId: string, token: string, expiresAt: Date): Promise<void> {
  await query(
    `INSERT INTO tracking_links (quote_request_id, token_hash, expires_at, created_at)
     VALUES ($1, $2, $3, NOW())`,
    [quoteRequestId, hashToken(token), expiresAt],
  )
}

export async function countTrackingLinks(quoteRequestId: string): Promise<number> {
  const rows = await query<{ count: string }>(
    'SELECT COUNT(*) AS count FROM tracking_links WHERE quote_request_id = $1',
    [quoteRequestId],
  )
  return Number(rows[0]?.count ?? 0)
}
