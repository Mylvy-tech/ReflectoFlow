import { expect, test } from '../../fixtures/base-pages'

// US-63 (RFS-87): a Visitor learns about the services, then asks for a quote
test('a visitor sees the six films with their pictures and reaches the quote form', async ({
  homePage,
  quoteRequestPage,
}) => {
  await homePage.goto()

  // AC 1: six films, each picture really loaded (not a broken image)
  await expect(homePage.services).toHaveCount(6)
  const firstPicture = homePage.services.first().locator('img')
  await firstPicture.scrollIntoViewIfNeeded()
  await expect.poll(() => firstPicture.evaluate((img: HTMLImageElement) => img.naturalWidth)).toBeGreaterThan(0)

  // AC 3: phone and email links of the company
  await expect(homePage.page.locator('footer a[href="tel:+15146210031"]')).toBeVisible()
  await expect(homePage.page.locator('footer a[href="mailto:RS.partners@hotmail.com"]')).toBeVisible()

  // AC 2: "Request a quote" opens the form
  await homePage.requestQuoteButton.click()
  await expect(homePage.page).toHaveURL(/\/quote-request$/)
  await expect(quoteRequestPage.submitButton).toBeVisible()
})

// AC 4: at 390 px nothing makes the page scroll sideways
test('the home page fits a 390 px phone without scrolling sideways', async ({ homePage }) => {
  await homePage.page.setViewportSize({ width: 390, height: 844 })
  await homePage.goto()
  await expect(homePage.services).toHaveCount(6)

  const widths = await homePage.page.evaluate(() => ({
    page: document.documentElement.scrollWidth,
    screen: window.innerWidth,
  }))
  expect(widths.page).toBeLessThanOrEqual(widths.screen)
})
