import { test } from '@playwright/test'
import { runUploadCase, uploadCases } from './document-upload-cases.mjs'

for (const [key, { title }] of Object.entries(uploadCases)) {
  test(title, async ({ page }) => {
    await runUploadCase(page, key)
  })
}
