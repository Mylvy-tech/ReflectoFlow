import { randomUUID } from 'node:crypto'
import { query } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import {
  deleteSiteEvaluationData,
  insertActiveSubcontractor,
  insertSiteEvaluation,
} from '../../../../shared/utils/site-evaluation-database'
import { completeSiteEvaluation, insertQuote } from '../../../../shared/utils/tracking-database'
import { expect, ownerTest as test } from '../../fixtures/auth-fixtures'

test('the Owner opens the approved quote from an awaiting installation in French and English', async ({ page, isMobile }) => {
  if (!isMobile) await page.setViewportSize({ width: 1440, height: 1000 })
  const suffix = randomUUID()
  const subcontractorEmail = 'project-subcontractor-' + suffix + '@example.org'
  const requestEmails: string[] = []
  const projectIds: number[] = []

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
      await completeSiteEvaluation(evaluationId)
      const quoteId = await insertQuote(evaluationId, 'SENT')
      const [job] = await query<{ id: number, quote_id: number }>(
        `INSERT INTO projects (quote_id, quote_request_id, status)
         SELECT $1, id, $3 FROM quote_requests WHERE quote_request_id = $2
         RETURNING id, quote_id`,
        [quoteId, requestId, status],
      )
      if (!job) throw new Error('The project fixture was not saved.')
      projectIds.push(job.id)
      jobs.push(job)
    }
    const [created, booked] = jobs
    if (!created || !booked) throw new Error('Missing project fixtures.')
    const installation = new Date('2030-01-11T14:00:00Z')
    installation.setUTCMinutes(booked.id)
    await query(
      `INSERT INTO appointments (project_id, appointment_type, status, starts_at, ends_at)
       VALUES ($1, 'INSTALLATION', 'SCHEDULED', $2, $3)`,
      [booked.id, installation, new Date(installation.getTime() + 3600000)],
    )

    await page.goto('/owner')
    const viewProjects = page.getByRole('region', { name: 'Projets' }).getByRole('link', { name: 'Voir les projets' })
    await viewProjects.focus()
    await page.keyboard.press('Enter')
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
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL('/owner/projects?status=SCHEDULED')
    await expect(scheduled).toHaveAttribute('aria-current', 'page')
    await expect(page.getByRole('heading', { name: projectTitle })).toHaveCount(0)
    const scheduledTitle = 'Projet ' + booked.id + ' · Jordan Bouchard'
    await page.getByRole('article', { name: scheduledTitle }).getByRole('link', { name: 'Ouvrir le projet' }).click()
    await expect(page).toHaveURL('/owner/projects/' + booked.id)
    await expect(page.getByText('Nombre de fenêtres : 1')).toBeVisible()
    await expect(page.getByText('Types de films : Protection solaire')).toBeVisible()
    await page.getByRole('link', { name: 'Retour aux projets' }).click()
    await expect(scheduled).toHaveAttribute('aria-current', 'page')
    await awaiting.click()
    await expect(page.getByRole('heading', { name: projectTitle })).toBeVisible()

    const open = page.getByRole('article', { name: projectTitle })
      .getByRole('link', { name: 'Ouvrir le projet', exact: true })
    await open.focus()
    await page.keyboard.press('Enter')

    await expect(page).toHaveURL('/owner/projects/' + created.id)
    await expect(page.getByRole('heading', { level: 1, name: projectTitle })).toBeVisible()
    await expect(page.getByText('Client : Camille Desjardins', { exact: true })).toBeVisible()
    await expect(page.getByText('Soumission approuvée : n° ' + created.quote_id, { exact: true })).toBeVisible()
    await expect(page.getByText('25, rue Saint-Paul, Montréal', { exact: true })).toBeVisible()
    await expect(page.getByText('Date d’installation : à confirmer', { exact: true })).toBeVisible()

    await page.getByRole('link', { name: 'Voir la soumission' }).click()
    await expect(page).toHaveURL('/owner/projects/' + created.id + '/quote')
    await expect(page.getByRole('heading', { level: 1, name: 'Soumission approuvée : n° ' + created.quote_id })).toBeVisible()
    await expect(page.getByText('TPS', { exact: true })).toBeVisible()
    await expect(page.getByText('TVQ', { exact: true })).toBeVisible()
    await expect(page.getByText(/402,41/)).toBeVisible()
    await page.getByRole('link', { name: 'Retour au projet', exact: true }).click()
    await expect(page).toHaveURL('/owner/projects/' + created.id)

    await page.getByRole('button', { name: 'Passer à l’anglais' }).click()
    await expect(page.getByRole('heading', { level: 1, name: 'Project ' + created.id + ' · Camille Desjardins' })).toBeVisible()
    await expect(page.getByText('Approved quote: #' + created.quote_id, { exact: true })).toBeVisible()
    await expect(page.getByText('Installation date: To be confirmed', { exact: true })).toBeVisible()

    const viewQuote = page.getByRole('link', { name: 'View quote', exact: true })
    await viewQuote.focus()
    await page.keyboard.press('Enter')
    await expect(page.getByRole('heading', { level: 1, name: 'Approved quote: #' + created.quote_id })).toBeVisible()
    await expect(page.getByText(/2 m² × .*100\.00\/m²/)).toBeVisible()
    await expect(page.getByText('GST', { exact: true })).toBeVisible()
    await expect(page.getByText('QST', { exact: true })).toBeVisible()
    await expect(page.getByText('$402.41', { exact: true })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Send to client' })).toHaveCount(0)
    await page.getByRole('link', { name: 'Back to project', exact: true }).click()
    await expect(page).toHaveURL('/owner/projects/' + created.id)

    const back = page.getByRole('link', { name: 'Back to projects' })
    await viewQuote.focus()
    await page.keyboard.press('Tab')
    await expect(back).toBeFocused()
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL('/owner/projects')
    await expect(page.getByRole('link', { name: 'Awaiting scheduling' })).toHaveAttribute('aria-current', 'page')
    await expect(page.getByRole('heading', { name: 'Project ' + created.id + ' · Camille Desjardins' })).toBeVisible()

    await page.getByRole('link', { name: 'Dashboard', exact: true }).click()
    await page.getByRole('region', { name: 'Projects' }).getByRole('link', { name: 'View projects' }).click()
    await expect(page.getByRole('heading', { name: 'Project ' + created.id + ' · Camille Desjardins' })).toBeVisible()
  } finally {
    await query('DELETE FROM appointments WHERE project_id = ANY($1::int[])', [projectIds])
    await query('DELETE FROM projects WHERE id = ANY($1::int[])', [projectIds])
    await deleteSiteEvaluationData(requestEmails, [subcontractorEmail])
  }
})
