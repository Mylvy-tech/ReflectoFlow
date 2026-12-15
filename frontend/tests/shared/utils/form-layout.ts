// US-66: checks that a form page uses the shared form layout (FormPage.vue)
import { expect, type Page } from '@playwright/test'

export const desktop = { width: 1440, height: 900 }
export const phone = { width: 390, height: 844 }

// WCAG contrast ratio of two CSS colours given as "rgb(r, g, b)"
function contrastRatio(foreground: string, background: string): number {
  const luminance = (color: string) => {
    const [r, g, b] = (color.match(/\d+(\.\d+)?/g) ?? []).slice(0, 3).map(Number).map((value) => {
      const channel = value / 255
      return channel <= 0.03928 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4
    })
    return 0.2126 * r! + 0.7152 * g! + 0.0722 * b!
  }
  const [light, dark] = [luminance(foreground), luminance(background)].sort((a, b) => b - a)
  return (light! + 0.05) / (dark! + 0.05)
}

// AC 1 (computer): the card is at most 720 px wide and centered, with the title above it
export async function expectCenteredCard(page: Page) {
  const card = page.locator('[data-test="form-page-card"]')
  await expect(card).toBeVisible({ timeout: 15_000 })
  await expect(page.locator('[data-test="form-page"] .form-page-heading h1')).toBeVisible()

  const box = (await card.boundingBox())!
  const pageWidth = await page.evaluate(() => document.documentElement.clientWidth)
  expect(box.width).toBeLessThanOrEqual(720)
  const spaceLeft = box.x
  const spaceRight = pageWidth - box.x - box.width
  expect(Math.abs(spaceLeft - spaceRight)).toBeLessThanOrEqual(2)
}

// AC 2 (phone): the card takes the full width and nothing scrolls sideways
export async function expectFullWidthCard(page: Page) {
  const card = page.locator('[data-test="form-page-card"]')
  await expect(card).toBeVisible({ timeout: 15_000 })

  const box = (await card.boundingBox())!
  const { pageWidth, scrollWidth } = await page.evaluate(() => ({
    pageWidth: document.documentElement.clientWidth,
    scrollWidth: document.documentElement.scrollWidth,
  }))
  expect(box.width).toBeGreaterThanOrEqual(pageWidth - 1)
  expect(scrollWidth).toBeLessThanOrEqual(pageWidth)
}

// AC 3: the title and texts on the grey background, and the labels on the white card,
// keep a contrast of at least 4.5:1
export async function expectReadableContrast(page: Page) {
  const pairs = await page.evaluate(() => {
    const formPage = document.querySelector('[data-test="form-page"]')!
    const card = formPage.querySelector('[data-test="form-page-card"]')!
    const color = (element: Element) => getComputedStyle(element).color
    const pageBackground = getComputedStyle(formPage).backgroundColor
    const cardBackground = getComputedStyle(card).backgroundColor
    const onPage = [...formPage.querySelectorAll('.form-page-heading :is(h1, p, a)')]
      .map((element) => ({ text: element.textContent?.trim() ?? '', color: color(element), background: pageBackground }))
    const onCard = [...card.querySelectorAll('label, legend, h2, p')]
      .filter((element) => getComputedStyle(element).backgroundColor === 'rgba(0, 0, 0, 0)')
      .map((element) => ({ text: element.textContent?.trim() ?? '', color: color(element), background: cardBackground }))
    return [...onPage, ...onCard].filter((pair) => pair.text !== '')
  })

  expect(pairs.length).toBeGreaterThan(0)
  for (const pair of pairs) {
    expect(contrastRatio(pair.color, pair.background), `contrast of "${pair.text.slice(0, 40)}"`)
      .toBeGreaterThanOrEqual(4.5)
  }
}
