# frontend

This template should help get you started developing with Vue 3 in Vite.

## Recommended IDE Setup

[VS Code](https://code.visualstudio.com/) + [Vue (Official)](https://marketplace.visualstudio.com/items?itemName=Vue.volar) (and disable Vetur).

## Recommended Browser Setup

- Chromium-based browsers (Chrome, Edge, Brave, etc.):
  - [Vue.js devtools](https://chromewebstore.google.com/detail/vuejs-devtools/nhdogjmejiglipccpnnnanhbledajbpd)
  - [Turn on Custom Object Formatter in Chrome DevTools](http://bit.ly/object-formatters)
- Firefox:
  - [Vue.js devtools](https://addons.mozilla.org/en-US/firefox/addon/vue-js-devtools/)
  - [Turn on Custom Object Formatter in Firefox DevTools](https://fxdx.dev/firefox-devtools-custom-object-formatters/)

## Type Support for `.vue` Imports in TS

TypeScript cannot handle type information for `.vue` imports by default, so we replace the `tsc` CLI with `vue-tsc` for type checking. In editors, we need [Volar](https://marketplace.visualstudio.com/items?itemName=Vue.volar) to make the TypeScript language service aware of `.vue` types.

## Customize configuration

See [Vite Configuration Reference](https://vite.dev/config/).

## Project Setup

```sh
npm install
```

### Compile and Hot-Reload for Development

```sh
npm run dev
```

### Type-Check, Compile and Minify for Production

```sh
npm run build
```

### Run Unit Tests with [Vitest](https://vitest.dev/)

```sh
npm run test:unit
```

### Run browser tests with [Playwright](https://playwright.dev/)

Start a test PostgreSQL database using the settings in the repository's `.env.example`. You can use `docker compose up -d db` from the repository root after setting up `.env`. With Java 21 available, run the suite from `frontend/`.

```sh
npm ci
npx playwright install chromium webkit
npm run test:e2e
```

On Linux, add `--with-deps` to the browser install command to install system packages.
Playwright starts Vite on `localhost:4174` and the WebFlux test application on `127.0.0.1:8081`. It runs the tests in `tests/` on desktop Chromium and emulated Mobile Safari (WebKit).
The test application uses PostgreSQL and a Clerk substitute for test accounts and invitations.

Each portal under `tests/portals/` keeps its use-case specs, fixtures, and page objects together.
The Visitor portal covers quote requests. The Owner portal covers adding and inviting a Subcontractor.
Place reusable test data and utilities in `tests/shared/data/` and `tests/shared/utils/`.

Each `npm run test:e2e` run writes a timestamped `test-report-*.txt` file in `test-reports/`.
The text report groups results by use-case folder and shows the browser, duration, and totals.
Run `npx playwright show-report` to open the HTML report or `npm run test:e2e -- --ui` to debug interactively.

GitHub Actions runs the suite on pull requests targeting `main` and pushes to `main`.
Download the `playwright-text-report` and `playwright-report` artifacts from the run page for the text and HTML reports, including when tests fail.

The Owner tests sign in without Clerk. Before the tests, Playwright starts a test token provider (`tests/shared/auth/`) on port `E2E_JWKS_PORT` (4180 by default) and signs tokens with its own key. The API must check tokens against that provider, so start it with these values (CI sets them in `.github/workflows/playwright.yml`):

```sh
CLERK_ISSUER=http://e2e.reflectoflow.test
# API in Docker (docker compose --profile app up):
CLERK_JWKS_URL=http://host.docker.internal:4180/.well-known/jwks.json
# API started from the IDE on your machine:
# CLERK_JWKS_URL=http://localhost:4180/.well-known/jwks.json
```

The tests read `CLERK_ISSUER` too, so both sides use the same value.

### Lint with [ESLint](https://eslint.org/)

```sh
npm run lint
```
