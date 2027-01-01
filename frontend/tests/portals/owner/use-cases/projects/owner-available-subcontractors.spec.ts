import { randomUUID } from 'node:crypto'
import { insertAvailability } from '../../../../shared/utils/availability-database'
import { query } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  insertActiveSubcontractor,
  insertSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { completeSiteEvaluation, insertQuote } from '../../../../shared/utils/tracking-database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'

const DAY_MS = 24 * 60 * 60 * 1000
const HOUR_MS = 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000

const requestEmails: string[] = []
const subcontractorEmails: string[] = []

test.afterEach(async () => {
  const emails = subcontractorEmails.splice(0)
  await query(
    'DELETE FROM subcontractor_availabilities WHERE subcontractor_id IN (SELECT id FROM subcontractors WHERE email = ANY($1))',
    [emails],
  )
  await query(
    `DELETE FROM appointments WHERE project_id IN (
       SELECT p.id FROM projects p JOIN quote_requests q ON q.id = p.quote_request_id WHERE q.email = ANY($1))`,
    [requestEmails],
  )
  await deleteSiteEvaluationData(requestEmails.splice(0), emails)
})

function bookedTime() {
  const startsAt = new Date(Date.now() + (300 + Math.floor(Math.random() * 5000)) * DAY_MS)
  startsAt.setUTCHours(1, 0, 0, 0)
  return { startsAt, endsAt: new Date(startsAt.getTime() + 2 * HOUR_MS) }
}

async function linkedSubcontractor(fullName: string) {
  const email = 'available-' + randomUUID() + '@example.org'
  subcontractorEmails.push(email)
  const [row] = await query<{ id: number }>(
    `INSERT INTO subcontractors (full_name, email, phone, active, clerk_user_id, invitation_status)
     VALUES ($1, $2, '5145550100', TRUE, $3, 'FAILED') RETURNING id`,
    [fullName, email, 'user_' + randomUUID()],
  )
  if (!row) throw new Error('The Subcontractor fixture was not saved.')
  return row.id
}

async function scheduledProject(clientName: string, startsAt: Date, endsAt: Date) {
  const email = 'scheduled-' + randomUUID() + '@example.org'
  requestEmails.push(email)
  const evaluator = 'evaluator-' + randomUUID() + '@example.org'
  subcontractorEmails.push(evaluator)
  const evaluatorId = await insertActiveSubcontractor('Taylor James', evaluator)
  const requestId = await insertQuoteRequest({
    name: clientName,
    email,
    phone: '5145550123',
    street: '25, rue Saint-Paul',
    city: 'Montréal',
    province: 'QC',
    postalCode: 'H2Y 1G9',
    projectType: 'RESIDENTIAL',
    windowCount: 1,
    status: 'QUOTED',
    requestedAt: new Date(),
  })
  const evaluationId = await insertSiteEvaluation(requestId, evaluatorId, new Date('2027-01-05T14:00:00Z'), new Date('2027-01-05T15:00:00Z'))
  await completeSiteEvaluation(evaluationId)
  const quoteId = await insertQuote(evaluationId, 'SENT')
  const [project] = await query<{ id: number }>(
    `INSERT INTO projects (quote_id, quote_request_id, status)
     SELECT $1, id, 'SCHEDULED' FROM quote_requests WHERE quote_request_id = $2 RETURNING id`,
    [quoteId, requestId],
  )
  if (!project) throw new Error('The project fixture was not saved.')
  await query(
    `INSERT INTO appointments (project_id, appointment_type, status, starts_at, ends_at)
     VALUES ($1, 'INSTALLATION', 'SCHEDULED', $2, $3)`,
    [project.id, startsAt, endsAt],
  )
  return project.id
}

test('the Owner checks who is available at the booked time, in French and in English', async ({ page }) => {
  const { startsAt, endsAt } = bookedTime()
  const available = await linkedSubcontractor('Alice Disponible')
  const partial = await linkedSubcontractor('Bruno Partiel')
  await insertAvailability(available, new Date(startsAt.getTime() - HOUR_MS), new Date(endsAt.getTime() + HOUR_MS))
  await insertAvailability(partial, new Date(startsAt.getTime() + HOUR_MS), new Date(endsAt.getTime() + HOUR_MS))
  const projectId = await scheduledProject('Jordan Bouchard', startsAt, endsAt)

  await page.goto('/owner/projects/' + projectId)
  await expect(page.getByRole('heading', { level: 1, name: 'Projet ' + projectId + ' · Jordan Bouchard' }))
    .toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await page.getByRole('button', { name: 'Vérifier la disponibilité' }).click()

  const names = page.locator('[data-test="available-subcontractor"]')
  await expect(names.filter({ hasText: 'Alice Disponible' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(names.filter({ hasText: 'Bruno Partiel' })).toHaveCount(0)

  await page.getByRole('button', { name: 'Passer à l’anglais' }).click()
  await page.getByRole('button', { name: 'Check availability' }).click()
  await expect(names.filter({ hasText: 'Alice Disponible' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
})

test('the Owner is told when nobody is available, and the project stays scheduled', async ({ page }) => {
  const { startsAt, endsAt } = bookedTime()
  await linkedSubcontractor('Chloé Sans Disponibilité')
  const projectId = await scheduledProject('Sophie Amelin', startsAt, endsAt)

  await page.goto('/owner/projects/' + projectId)
  await page.getByRole('button', { name: 'Vérifier la disponibilité' }).click()

  await expect(page.locator('[data-test="availability-none"]'))
    .toContainText('Aucun sous-traitant n’est disponible à cette heure.', { timeout: LOAD_TIMEOUT_MS })
  await expect(page.getByText('Planifié', { exact: true })).toBeVisible()
  const [saved] = await query<{ status: string }>('SELECT status FROM projects WHERE id = $1', [projectId])
  expect(saved?.status).toBe('SCHEDULED')
})
