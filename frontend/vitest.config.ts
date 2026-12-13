import { fileURLToPath } from 'node:url'
import { configDefaults, defineConfig } from 'vitest/config'

export default defineConfig({
  resolve: {
    alias: { '~': fileURLToPath(new URL('./app', import.meta.url)) }
  },
  test: {
    exclude: [...configDefaults.exclude, 'e2e/**'],
    mockReset: true,
    unstubGlobals: true
  }
})
