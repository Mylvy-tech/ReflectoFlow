import { testLinkedSubcontractor } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { deleteAvailabilities, findAvailabilities } from '../../../../shared/utils/availability-database'
import { linkedSubcontractor } from '../../../../shared/utils/site-evaluation-database'
import { expect, test } from '../../fixtures/subcontractor-pages'

const DAY_MS = 24 * 60 * 60 * 1000
const LOAD_TIMEOUT_MS = 15_000
const BUSINESS_TIME_ZONE = 'America/Toronto'
const API = process.env.REFLECTOFLOW_TEST_API_URL

const usedDays: { from: Date; to: Date }[] = []

function me() {
  return linkedSubcontractor(testLinkedSubcontractor.name, testLinkedSubcontractor.email, testLinkedSubcontractor.clerkUserId)
}

function newDay() {
  const noon = new Date(Date.now() + (200 + Math.floor(Math.random() * 5000)) * DAY_MS)
  noon.setUTCHours(12, 0, 0, 0)
  const day = {
    date: noon.toISOString().slice(0, 10),
    label: new Intl.DateTimeFormat('fr', {
      weekday: 'long', year: 'numeric', month: 'long', day: 'numeric', timeZone: BUSINESS_TIME_ZONE,
    }).format(noon),
    from: new Date(noon.getTime() - DAY_MS),
    to: new Date(noon.getTime() + DAY_MS),
  }
  usedDays.push(day)
  return day
}

test.afterEach(async () => {
  const subcontractorId = await me()
  for (const day of usedDays.splice(0)) await deleteAvailabilities(subcontractorId, day.from, day.to)
})

test('the Subcontractor adds an availability, keeps it after a reload, and the Owner sees it', async ({
  page, request, availabilityPage,
}) => {
  const day = newDay()
  const subcontractorId = await me()

  await availabilityPage.open()
  await availabilityPage.addSlot(day.date, '09:00', '11:30')

  const item = availabilityPage.itemOn(day.label)
  await expect(item).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(item).toContainText('09:00')
  await expect(item).toContainText('11:30')

  await page.reload()
  await expect(availabilityPage.itemOn(day.label)).toBeVisible({ timeout: LOAD_TIMEOUT_MS })

  const [saved] = await findAvailabilities(subcontractorId, day.from, day.to)
  const seen = await request.get(`${API}/api/subcontractors/${subcontractorId}/availabilities`, {
    headers: { Authorization: 'Bearer ' + testCredentials.ownerToken, 'Accept-Language': 'fr' },
  })
  expect(seen.status()).toBe(200)
  const body = await seen.json()
  expect(body.timeZone).toBe(BUSINESS_TIME_ZONE)
  expect(body.availabilities.map((availability: { id: number }) => availability.id)).toContain(saved?.id)
})

test('an end before the start or a past date shows an error and nothing is saved', async ({
  request, availabilityPage,
}) => {
  const day = newDay()
  const subcontractorId = await me()

  await availabilityPage.open()
  await availabilityPage.addSlot(day.date, '11:00', '09:00')
  await expect(availabilityPage.fieldError('endTime')).toContainText('heure de fin après')
  await expect(availabilityPage.endTime).toBeFocused()

  await availabilityPage.addSlot('2020-01-15', '09:00', '11:00')
  await expect(availabilityPage.fieldError('date')).toContainText('date à venir')
  await expect(availabilityPage.date).toBeFocused()

  const refused = await request.post(`${API}/api/subcontractors/me/availabilities`, {
    headers: { Authorization: 'Bearer ' + testCredentials.subcontractorToken, 'Accept-Language': 'fr' },
    data: { date: day.date, startTime: '11:00', endTime: '09:00' },
  })
  expect(refused.status()).toBe(400)
  expect(await findAvailabilities(subcontractorId, day.from, day.to)).toHaveLength(0)
})

test('the Subcontractor removes an availability', async ({ page, availabilityPage }) => {
  const day = newDay()
  const subcontractorId = await me()

  await availabilityPage.open()
  await availabilityPage.addSlot(day.date, '13:00', '15:00')
  const item = availabilityPage.itemOn(day.label)
  await expect(item).toBeVisible({ timeout: LOAD_TIMEOUT_MS })

  await item.getByRole('button', { name: /^Retirer/ }).click()
  await expect(item).toHaveCount(0)
  expect(await findAvailabilities(subcontractorId, day.from, day.to)).toHaveLength(0)

  await page.reload()
  await expect(page.getByRole('heading', { level: 1, name: 'Mes disponibilités' })).toBeVisible({ timeout: LOAD_TIMEOUT_MS })
  await expect(availabilityPage.itemOn(day.label)).toHaveCount(0)
})
