import { testClient } from '../../../../shared/data/accountDetails'
import { testCredentials } from '../../../../shared/data/credentials'
import { buildQuoteRequest, buildSubmittedQuoteRequest } from '../../../../shared/data/quote-request.data'
import { deleteQuoteRequests } from '../../../../shared/utils/database'
import { insertQuoteRequest } from '../../../../shared/utils/quote-request-database'
import { expect, test } from '../../../visitor/fixtures/base-pages'

// US-11 (RFS-27): a guest sends a request, then finds it in their account.
// Clerk's own sign-up box is replaced by the test account; it is tested in tests/clerk/sign-up.spec.ts.

const emails: string[] = []

test.afterEach(async () => {
  await deleteQuoteRequests(emails.splice(0))
})

// AC 1. Fails if the guest request is missing from My requests, or if another person's request is shown.
test('a guest finds their request in My requests after creating an account', async ({ page, quoteRequestPage }, testInfo) => {
  const mine = { ...buildQuoteRequest(), email: testClient.requestsEmailFor(testInfo.project.name) }
  const other = buildSubmittedQuoteRequest('someone-else', new Date())
  emails.push(mine.email, other.email)
  const otherReference = await insertQuoteRequest(other)

  await quoteRequestPage.goto()
  await quoteRequestPage.fillIn(mine)
  await quoteRequestPage.submit()
  const reference = (await quoteRequestPage.reference.innerText()).trim()
  await expect(page.locator('[data-test="create-account"]')).toHaveAttribute('href', '/sign-up')

  // The account now exists, with the same verified email
  await page.evaluate(({ key, role }) => sessionStorage.setItem(key, role), {
    key: testCredentials.roleKey,
    role: testCredentials.clientRole,
  })
  await page.goto('/client/requests')

  const request = page.locator('[data-test="my-request"]').filter({ hasText: reference })
  await expect(request).toHaveCount(1)
  await expect(request.locator('[data-test="my-request-status"]')).toHaveText('Reçue')
  await expect(page.getByText(otherReference)).toHaveCount(0)
})
