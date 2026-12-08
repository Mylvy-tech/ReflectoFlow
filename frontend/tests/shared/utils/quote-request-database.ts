import { randomUUID } from 'node:crypto'
import { query } from './database'

export interface QuoteRequestRow {
  name: string
  email: string
  phone: string
  street: string
  city: string
  province: string
  postalCode: string
  projectType: string
  windowCount: number
  status: string
  requestedAt: Date
}

export async function insertQuoteRequest(row: QuoteRequestRow): Promise<string> {
  const quoteRequestId = randomUUID()
  await query(
    `INSERT INTO quote_requests
       (quote_request_id, name, email, phone, street, city, province, postal_code,
        project_type, requested_window_count, requested_at, status)
     VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12)`,
    [
      quoteRequestId,
      row.name,
      row.email,
      row.phone,
      row.street,
      row.city,
      row.province,
      row.postalCode,
      row.projectType,
      String(row.windowCount),
      row.requestedAt.toISOString(),
      row.status,
    ],
  )
  return quoteRequestId
}

export async function setQuoteRequestStatus(quoteRequestId: string, status: string): Promise<void> {
  await query('UPDATE quote_requests SET status = $1 WHERE quote_request_id = $2', [status, quoteRequestId])
}
