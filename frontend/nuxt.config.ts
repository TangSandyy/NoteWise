// https://nuxt.com/docs/api/configuration/nuxt-config
export default defineNuxtConfig({
  modules: [
    '@nuxt/eslint',
    '@nuxt/ui',
    '@pinia/nuxt'
  ],

  ssr: false,

  devtools: {
    enabled: true
  },

  css: ['~/assets/css/main.css'],

  router: {
    options: {
      hashMode: true
    }
  },

  ui: {
    eslint: {
      rules: {
        'no-unknown-classes': 'error',
        'no-conflicting-classes': 'error',
        'no-palette-colors': 'error'
      }
    }
  },

  runtimeConfig: {
    public: {
      apiBaseUrl: 'http://localhost:8080',
      keycloakUrl: 'http://localhost:8180',
      keycloakRealm: 'notewise',
      keycloakClientId: 'notewise-frontend'
    }
  },

  compatibilityDate: '2026-06-30',

  typescript: {
    appTsConfig: {
      include: ['../tests/**/*.test.ts']
    },
    nodeTsConfig: {
      include: ['../vitest.config.ts', '../playwright.config.ts', '../e2e/**/*.ts'],
      compilerOptions: {
        types: ['node']
      }
    }
  },

  eslint: {
    config: {
      stylistic: {
        commaDangle: 'never',
        braceStyle: '1tbs'
      }
    }
  }
})
