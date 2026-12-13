const origin = 'http://127.0.0.1:4175'
const desktop = process.env.LIGHTHOUSE_DEVICE === 'desktop'

module.exports = {
  ci: {
    collect: {
      startServerCommand: 'npm run preview -- --mode e2e --config tests/audits/vite.config.ts',
      startServerReadyPattern: '127.0.0.1:4175',
      url: ['/quote-request', '/owner', '/owner/quote-requests'].map((path) => origin + path),
      numberOfRuns: 3,
      settings: {
        ...(desktop ? { preset: 'desktop' } : {}),
        screenEmulation: desktop
          ? { mobile: false, width: 1440, height: 900, deviceScaleFactor: 1, disabled: false }
          : { mobile: true, width: 390, height: 844, deviceScaleFactor: 3, disabled: false },
        onlyCategories: ['performance', 'accessibility', 'best-practices', 'seo'],
      },
    },
    assert: {
      assertions: {
        'http-status-code': 'error',
        'categories:accessibility': ['warn', { minScore: 0.95, aggregationMethod: 'median' }],
      },
    },
    upload: {
      target: 'filesystem',
      outputDir: './lighthouse-reports',
    },
  },
}
