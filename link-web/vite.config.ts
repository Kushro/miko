import { svelte } from '@sveltejs/vite-plugin-svelte'
import { defineConfig } from 'vitest/config'
import { linkMock } from './mock/plugin.ts'

// The phone serves the build at `/` from the APK assets folder `link/`.
// Gradle (link-web/build.gradle.kts) runs `vite build` and copies `dist/` into the app's generated assets.
export default defineConfig({
  // `npm run dev` without a phone uses the mock in mock/ (pairing code 123456, controls at /__mock/help).
  plugins: [svelte(), ...(process.env.LINK_PHONE ? [] : [linkMock()])],
  base: '/',
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    target: 'es2022',
    // Keep file names hashed so the phone can serve them with long-lived Cache-Control.
    assetsDir: 'assets',
  },
  server: {
    // `npm run dev` against a phone: LINK_PHONE=http://192.168.1.42:4567 npm run dev
    proxy: process.env.LINK_PHONE
      ? {
          '/api': { target: process.env.LINK_PHONE, ws: true, changeOrigin: true },
          '/img': { target: process.env.LINK_PHONE, changeOrigin: true },
        }
      : undefined,
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
})
