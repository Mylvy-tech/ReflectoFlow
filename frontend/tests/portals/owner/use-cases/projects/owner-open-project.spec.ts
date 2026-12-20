import { randomUUID } from 'node:crypto'
import { query } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  insertActiveSubcontractor,
  insertSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'

test('the Owner opens an awaiting installation and returns to the queue in French and English', async ({ page }) => {
  const suffix = randomUUID()
  const subcontractorEmail = 'project-subcontractor-' + suffix + '@example.org'
  const requestEmails: string[] = []
  const projectIds: string[] = []

  try {
    const subcontractorId = await insertActiveSubcontractor('Taylor James', subcontractorEmail)
    const starts = new Date('2027-01-12T14:00:00Z')
    const ends = new Date('2027-01-12T15:00:00Z')
    const jobs = []
    for (const [clientName, status] of [
      ['Camille Desjardins', 'CREATED'],
      ['Jordan Bouchard', 'SCHEDULED'],
    ]) {
      const email = status.toLowerCase() + '-' + suffix + '@example.org'
      requestEmails.push(email)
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
        requestedAt: new Date('2027-01-10T15:00:00Z'),
      })
      const evaluationId = await insertSiteEvaluation(requestId, subcontractorId, starts, ends)
      const projectId = randomUUID()
      projectIds.push(projectId)
      const [job] = await query<{ id: number, quote_id: number }>(
        `WITH sent_quote AS (
           INSERT INTO quotes (site_evaluation_id, status, material_amount, labour_amount, subtotal,
             gst_amount, qst_amount, total_amount, labour_hours, hourly_rate, sent_at, expires_at)
             VALUES ($1, 'SENT', 60, 40, 100, 5, 9.98, 114.98, 1, 40, now(), now() + interval '30 days')
             RETURNING id
         )
         INSERT INTO projects (project_id, quote_id, quote_request_id, status)
         SELECT $2, sent_quote.id, quote_requests.id, $4
           FROM sent_quote CROSS JOIN quote_requests WHERE quote_request_id = $3
         RETURNING id, quote_id`,
        [evaluationId, projectId, requestId, status],
      )
      if (!job) throw new Error('The project fixture was not saved.')
      jobs.push({ ...job, projectId })
    }
    const [created] = jobs
    if (!created) throw new Error('The awaiting project fixture was not saved.')

    await page.goto('/owner')
    await page.getByRole('link', { name: 'Projets' }).click()
    await expect(page.getByRole('heading', { level: 1, name: 'Projets' })).toBeVisible()
    const awaiting = page.getByRole('link', { name: 'À planifier', exact: true })
    const scheduled = page.getByRole('link', { name: 'Planifiés', exact: true })
    await expect(awaiting).toHaveAttribute('aria-current', 'page')
    await expect(scheduled).toHaveAttribute('href', '/owner/projects?status=SCHEDULED')
    const projectTitle = 'Projet ' + created.id + ' · Camille Desjardins'
    await expect(page.getByRole('heading', { name: projectTitle })).toBeVisible()
    await expect(page.getByText('Jordan Bouchard')).toHaveCount(0)

    await page.keyboard.press('Tab')
    await expect(awaiting).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(scheduled).toBeFocused()

    const open = page.getByRole('link', { name: 'Ouvrir le projet', exact: true })
      .and(page.locator('a[href="/owner/projects/' + created.projectId + '"]'))
    await open.focus()
    await page.keyboard.press('Enter')

    await expect(page).toHaveURL('/owner/projects/' + created.projectId)
    await expect(page.getByRole('heading', { level: 1, name: projectTitle })).toBeVisible()
    await expect(page.getByText('Client : Camille Desjardins', { exact: true })).toBeVisible()
    await expect(page.getByText('Soumission approuvée : n° ' + created.quote_id, { exact: true })).toBeVisible()
    await expect(page.getByText('25, rue Saint-Paul, Montréal', { exact: true })).toBeVisible()
    await expect(page.getByText('Date d’installation : à confirmer', { exact: true })).toBeVisible()

    await page.getByRole('button', { name: 'Passer à l’anglais' }).click()
    await expect(page.getByRole('heading', { level: 1, name: 'Project ' + created.id + ' · Camille Desjardins' })).toBeVisible()
    await expect(page.getByText('Approved quote: #' + created.quote_id, { exact: true })).toBeVisible()
    await expect(page.getByText('Installation date: To be confirmed', { exact: true })).toBeVisible()

    const back = page.getByRole('link', { name: 'Back to projects' })
    await page.getByRole('main').focus()
    await page.keyboard.press('Tab')
    await expect(back).toBeFocused()
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL('/owner/projects')
    await expect(page.getByRole('link', { name: 'Awaiting scheduling' })).toHaveAttribute('aria-current', 'page')
    await expect(page.getByRole('heading', { name: 'Project ' + created.id + ' · Camille Desjardins' })).toBeVisible()
  } finally {
    await query('DELETE FROM projects WHERE project_id = ANY($1::uuid[])', [projectIds])
    await deleteSiteEvaluationData(requestEmails, [subcontractorEmail])
  }
})
