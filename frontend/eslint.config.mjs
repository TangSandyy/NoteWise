// @ts-check
import withNuxt from './.nuxt/eslint.config.mjs'

export default withNuxt({
  files: ['app/**/*.vue'],
  rules: {
    'better-tailwindcss/no-unknown-classes': ['error', { ignore: ['^nw-'] }]
  }
})
