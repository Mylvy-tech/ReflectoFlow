const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const { collect, upload } = require('../../frontend/lighthouserc.cjs').ci

const reportDir = path.resolve(__dirname, '../../frontend', upload.outputDir)
const manifest = JSON.parse(readFileSync(path.join(reportDir, 'manifest.json'), 'utf8'))
const rows = []

for (const url of collect.url) {
  const runs = manifest.filter((run) => run.url === url)
  assert.equal(runs.length, collect.numberOfRuns, `Incomplete Lighthouse results for ${url}`)
  const representative = runs.filter((run) => run.isRepresentativeRun)
  assert.equal(representative.length, 1, `Missing or duplicate representative report for ${url}`)

  for (const run of runs) {
    const report = JSON.parse(readFileSync(path.join(reportDir, path.basename(run.jsonPath)), 'utf8'))
    assert.equal(report.finalDisplayedUrl ?? report.finalUrl, url, `Unexpected audited URL for ${url}`)
    assert.ok(!report.runtimeError, `Lighthouse could not audit ${url}`)
    const scores = collect.settings.onlyCategories.map((category) => {
      const score = report.categories[category]?.score
      assert.ok(Number.isFinite(score), `Missing ${category} score for ${url}`)
      return Math.round(score * 100)
    })
    if (run.isRepresentativeRun) rows.push(`| ${new URL(url).pathname} | ${scores.join(' | ')} |`)
  }
}

console.log('## Lighthouse CI')
console.log('')
console.log('| Page | Performance | Accessibility | Best Practices | SEO |')
console.log('| --- | ---: | ---: | ---: | ---: |')
console.log(rows.join('\n'))
