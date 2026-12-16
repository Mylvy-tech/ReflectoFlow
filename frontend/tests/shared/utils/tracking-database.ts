// US-28: moves a request through the steps the tracking page shows
import { query } from './database'

// The Subcontractor finished the site evaluation
export async function completeSiteEvaluation(siteEvaluationId: number): Promise<void> {
  await query(`UPDATE site_evaluations SET status = 'COMPLETED', completed_at = NOW() WHERE id = $1`, [
    siteEvaluationId,
  ])
}

// A quote of one line (2 m² of SOLAR at 100 $) + 150 $ of labour, with the Quebec taxes: 402.41 $ in all
export async function insertQuote(siteEvaluationId: number, status: 'DRAFT' | 'SENT'): Promise<void> {
  const [window] = await query<{ id: number }>(
    `INSERT INTO windows (site_evaluation_id, location, width_cm, height_cm, quantity, film_type)
     VALUES ($1, 'Living room', 200, 100, 1, 'SOLAR')
     RETURNING id`,
    [siteEvaluationId],
  )
  const [quote] = await query<{ id: number }>(
    `INSERT INTO quotes (site_evaluation_id, status, material_amount, labour_amount, subtotal,
                         gst_amount, qst_amount, total_amount, labour_hours, hourly_rate)
     VALUES ($1, $2, 200.00, 150.00, 350.00, 17.50, 34.91, 402.41, 2.00, 75.00)
     RETURNING id`,
    [siteEvaluationId, status],
  )
  if (!window || !quote) throw new Error('The quote was not saved.')
  await query(
    `INSERT INTO quote_lines (quote_id, window_id, film_type, area_sqm, price_per_sqm, line_total)
     VALUES ($1, $2, 'SOLAR', 2.0000, 100.00, 200.00)`,
    [quote.id, window.id],
  )
}
