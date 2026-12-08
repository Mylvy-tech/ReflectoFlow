import type { Locator, Page } from '@playwright/test'
import { type Role, signTestToken } from '../../../../shared/auth/test-identity-provider'

const ACCESS_TOKEN_MODULE = '/src/auth/accessToken.ts'
const ROUTER_MODULE = '/src/router/index.ts'
const PAGE_PATH = '/owner/quote-requests'

export class NewQuoteRequestsPage {
  readonly rows: Locator
  readonly emptyNotice: Locator
  readonly errorNotice: Locator
  readonly retryButton: Locator

  constructor(private readonly page: Page) {
    this.rows = page.locator('[data-test="new-request-row"]')
    this.emptyNotice = page.locator('[data-test="new-requests-empty"]')
    this.errorNotice = page.locator('[data-test="new-requests-error"]')
    this.retryButton = page.locator('[data-test="new-requests-retry"]')
  }

  async open(role: Role) {
    const token = signTestToken(role)

    await this.page.goto('/')
    await this.page.evaluate(
      async ({ token, accessTokenModule, routerModule, pagePath }) => {
        const { setAccessTokenProvider } = await import(accessTokenModule)
        setAccessTokenProvider(async () => token)
        const { default: router } = await import(routerModule)
        await router.push(pagePath)
      },
      {
        token,
        accessTokenModule: ACCESS_TOKEN_MODULE,
        routerModule: ROUTER_MODULE,
        pagePath: PAGE_PATH,
      },
    )
    await this.page.waitForURL(`**${PAGE_PATH}`)
  }

  rowFor(clientName: string): Locator {
    return this.rows.filter({ hasText: clientName })
  }

  dateOf(row: Locator): Locator {
    return row.locator('[data-test="new-request-date"]')
  }
}
