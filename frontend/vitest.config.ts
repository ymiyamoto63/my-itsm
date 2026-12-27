import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config.ts'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'e2e/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      sequence: { shuffle: true },
      coverage: {
        enabled: 'CI' in process.env,
        provider: 'v8',
        include: ['src/**/*.{ts,vue}'],
        exclude: ['src/features/analytics/work-log/**'],
        reporter: ['json'],
        reportOnFailure: true,
      },
      env: { TZ: 'Pacific/Kiritimati' },
    },
  }),
)
