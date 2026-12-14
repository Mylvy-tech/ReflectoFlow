import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config.ts'

export default defineConfig((env) =>
  mergeConfig(viteConfig(env), {
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'tests/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      // The App tests mount the whole page; under coverage they can pass 5 s on a slow machine
      testTimeout: 15_000,
      // npm run test:coverage. main.ts only starts the app, so it is left out.
      coverage: {
        provider: 'v8',
        include: ['src/**/*.{ts,vue}'],
        exclude: ['src/main.ts', 'src/**/__tests__/**'],
        reporter: [
          'text',
          'html',
          'json-summary',
          ['lcov', { projectRoot: fileURLToPath(new URL('../', import.meta.url)) }],
        ],
      },
    },
  }),
)
