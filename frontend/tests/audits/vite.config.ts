import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { defineConfig, mergeConfig, type Plugin } from 'vite'
import appConfig from '../../vite.config.ts'
import type { NewQuoteRequest } from '../../src/types/newQuoteRequest'
import { testCredentials } from '../shared/data/credentials.ts'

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
  configurePreviewServer(server) {
    const { root, build } = server.config
    const indexHtml = readFileSync(resolve(root, build.outDir, 'index.html'), 'utf8')
    const { roleKey, ownerRole } = testCredentials
    const ownerHtml = indexHtml.replace(
      '<head>',
      `<head><script>sessionStorage.setItem(${JSON.stringify(roleKey)}, ${JSON.stringify(ownerRole)})</script>`,
    )

    server.middlewares.use((request, response, next) => {
      if (request.method !== 'GET') return next()
      const pathname = new URL(request.url ?? '/', origin).pathname
      const fixture = ownerReads.get(pathname)
      if (fixture) {
        response.setHeader('Content-Type', 'application/json')
        return response.end(JSON.stringify(fixture))
      }

      if (pathname === '/owner' || pathname === '/owner/quote-requests') {
        response.setHeader('Content-Type', 'text/html; charset=utf-8')
        return response.end(ownerHtml)
      }

      next()
    })
  },
}

export default defineConfig((env) =>
  mergeConfig(appConfig(env), {
    build: { outDir: 'node_modules/.cache/reflectoflow-lighthouse' },
    preview: { host: '127.0.0.1', port: 4175, strictPort: true },
    define: {
      'import.meta.env.REFLECTOFLOW_LIGHTHOUSE': 'true',
      'import.meta.env.VITE_API_URL': JSON.stringify(origin),
    },
    plugins: [auditFixtures],
  }),
)
