# CI audits and sprint review evidence

The [Quality and Accessibility Audits workflow](../.github/workflows/ci-audits.yml) runs on pull requests targeting `main` and on every push to `main`. The same workflow provides evidence throughout the project. [RFS-93](https://champlainsaintlambert.atlassian.net/browse/RFS-93)

## SonarQube Cloud setup

1. In SonarQube Cloud (EU region, `sonarcloud.io`), import `Mylvy-tech/ReflectoFlow` as a single project. Give the GitHub App access to ReflectoFlow. Use the built-in **Sonar way** quality gate and the default language profiles. [Sonar GitHub setup](https://docs.sonarsource.com/sonarqube-cloud/getting-started/github) · [Sonar way criteria](https://docs.sonarsource.com/sonarqube-cloud/standards/managing-quality-gates/introduction-to-quality-gates)
2. Select CI-based analysis under **Administration → Analysis Method** and disable Automatic Analysis. Use the project key and organization key shown by SonarQube Cloud. [Sonar analysis methods](https://docs.sonarsource.com/sonarqube-cloud/getting-started/github#analysis-methods)
3. Under [GitHub Actions settings](https://github.com/Mylvy-tech/ReflectoFlow/settings/secrets/actions), save `SONAR_TOKEN` as an Actions secret. Use a token scoped to analysis of this project if the plan supports it. In the **Variables** tab, add `SONAR_ORGANIZATION` and `SONAR_PROJECT_KEY` with the corresponding Cloud keys. [Sonar token management](https://docs.sonarsource.com/sonarqube-cloud/managing-your-account/managing-tokens)
4. Keep the GitHub Actions report comment and disable Sonar’s **Enable summary comment** option if the GitHub App also posts a conversation summary. The SonarQube Cloud job waits for the gate and the reporting job updates one PR comment with the result, revision and direct report link. [Sonar GitHub integration](https://docs.sonarsource.com/sonarqube-cloud/managing-your-projects/administering-your-projects/devops-platform-integration/github)
5. Verify the first CI analysis of `main`, then verify a PR run. Check that the Sonar dashboard indexes `backend/src/main` and `frontend/src`, imports JaCoCo and LCOV, and opens from the PR comment. Run the workflow manually on `main` if a fresh baseline is needed. [Sonar first analysis](https://docs.sonarsource.com/sonarqube-cloud/getting-started/first-analysis)

Lighthouse can audit fork and Dependabot PRs. SonarQube analysis and its comment run on team PRs from this repository, where GitHub provides the analysis secret and comment permissions. A run that fails before publishing analysis links to the Actions run and marks the gate unavailable. [GitHub fork workflow permissions](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflows-in-forked-repositories)

## Lighthouse reports

Open the workflow run summary for the **mobile (390 px)** and **desktop (1440 px)** score tables. Download `lighthouse-mobile` or `lighthouse-desktop` for the HTML, JSON and `manifest.json`. The artifacts are retained for 90 days. Use the entry marked `isRepresentativeRun` to select the representative result from the three runs for each page. [Lighthouse CI report format](https://github.com/GoogleChrome/lighthouse-ci/blob/main/docs/configuration.md#outputdir)

To run locally with Chrome installed, run `npm ci --ignore-scripts` and `npm run audit:lighthouse` from `frontend`. Set `LIGHTHOUSE_DEVICE` to `desktop` to use the desktop profile. The local HTML and JSON reports are in `frontend/lighthouse-reports/`.

The workflow audits the Visitor quote request form, the Owner dashboard and the Owner queue with one synthetic quote. It uses the French default and a loopback Vite test server with a fixture Owner session. Performance and SEO reflect this lab environment. Lighthouse reports the Performance, Accessibility, Best Practices and SEO categories. The initial accessibility target of 95 is advisory while the team establishes a baseline. Include keyboard and assistive-technology results when assessing overall accessibility. [Lighthouse accessibility scoring](https://developer.chrome.com/docs/lighthouse/accessibility/scoring) · [Lighthouse variability](https://github.com/GoogleChrome/lighthouse/blob/main/docs/variability.md)

## Use the evidence each sprint

Pin the workflow run from the `main` commit reviewed at sprint end. Record the SHA, workflow URL and scores in the sprint review notes. Download the two Lighthouse artifacts for sprint evidence needed beyond 90 days.

| Audit | Capture at sprint end | Interpret across sprints |
| --- | --- | --- |
| SonarQube Cloud | Overall measures from `main`, PR gate outcomes, new-code coverage and duplication, and findings that affected the gate | Compare overall measures with overall measures and new-code measures with the same scope. Identify the finding or changed coverage behind each significant movement. |
| Lighthouse CI | Four representative scores per page and device, with an HTML report link or archived report | Compare the same route, locale, fixture, device and tool versions. Use repeated results and the underlying accessibility findings to distinguish a regression from normal score variation. |

Use the first complete audit as the baseline if a previous sprint has no comparable evidence. Record any changes to the audit configuration alongside the comparison.
