import { defineConfig, mergeConfig, type Plugin } from 'vite'
import appConfig from '../../vite.config'
import type { NewQuoteRequest } from '../../src/types/newQuoteRequest'
import { testCredentials } from '../shared/data/credentials'

const origin = 'http://127.0.0.1:4175'
const auditQuote: NewQuoteRequest = {
  quoteRequestId: '1',
  name: 'Client exemple',
  street: '100 rue Exemple',
  city: 'Montréal',
  province: 'QC',
  postalCode: 'H2X 1Y4',
  projectType: 'RESIDENTIAL',
  requestedAt: '2026-11-30T15:00:00Z',
}
const ownerReads = new Map([
  ['/api/subcontractors/invitations/to-retry', []],
  ['/api/owner/quote-requests/new', [auditQuote]],
])

const auditFixtures: Plugin = {
  name: 'reflectoflow-lighthouse-fixtures',
  apply: 'serve',
  transformIndexHtml(_html, context) {
    const pathname = new URL(context.originalUrl ?? context.path, origin).pathname
    if (pathname !== '/owner' && pathname !== '/owner/quote-requests') return

    const { roleKey, ownerRole } = testCredentials
    return [{
      tag: 'script',
      children: `sessionStorage.setItem(${JSON.stringify(roleKey)}, ${JSON.stringify(ownerRole)})`,
      injectTo: 'head-prepend',
    }]
  },
  configureServer(server) {
    server.middlewares.use((request, response, next) => {
      const fixture = ownerReads.get(request.url ?? '')
      if (request.method !== 'GET' || !fixture) return next()

      response.setHeader('Content-Type', 'application/json')
      response.end(JSON.stringify(fixture))
    })
  },
}

export default defineConfig((env) =>
  mergeConfig(appConfig(env), {
    server: { host: '127.0.0.1', port: 4175, strictPort: true },
    define: { 'import.meta.env.VITE_API_URL': JSON.stringify(origin) },
    plugins: [auditFixtures],
  }),
)
