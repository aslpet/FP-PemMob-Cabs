import { bindings, defineConfig } from 'cf/config';

export default defineConfig({
  worker: {
    name: 'cabs-api-proxy',
    entrypoint: './src/index.ts',
    compatibilityDate: '2026-12-01',
    observability: {
      enabled: true,
      logs: {
        enabled: true,
        headSamplingRate: 1,
      },
      traces: {
        enabled: true,
        headSamplingRate: 0.05,
      },
      issues: {
        enabled: true,
      },
    },
    env: {
      FIREBASE_PROJECT_ID: bindings.text('fp-cabs'),
    },
  },
});
