import type { Page } from '@playwright/test'

export const corsHeaders = {
  'access-control-allow-origin': '*',
  'access-control-allow-methods': 'GET, POST, DELETE, OPTIONS',
  'access-control-allow-headers': 'authorization, content-type'
}

// Replace Keycloak redirects and token exchange so frontend e2e tests run without a real IdP.
export async function mockKeycloak(page: Page) {
  await page.route('**/_fonts/**', route => route.abort())
  await page.route(url => url.pathname.endsWith('/protocol/openid-connect/auth'), (route) => {
    const { searchParams } = new URL(route.request().url())
    const redirectUri = searchParams.get('redirect_uri')
    const state = searchParams.get('state')
    if (!redirectUri || !state) throw new Error('Mock Keycloak authorization requires redirect_uri and state')

    const callback = new URL(redirectUri)
    callback.searchParams.set('state', state)
    callback.searchParams.set('code', 'sample-code')
    return route.fulfill({ status: 302, headers: { location: callback.href } })
  })
  await page.route(url => url.pathname.endsWith('/protocol/openid-connect/token'), async (route) => {
    const request = route.request()
    const headers = {
      ...corsHeaders,
      'access-control-allow-origin': await request.headerValue('origin') ?? 'null',
      'access-control-allow-credentials': 'true'
    }
    if (request.method() === 'OPTIONS') return route.fulfill({ status: 204, headers })

    const claims = Buffer.from(JSON.stringify({ sub: 'sample-user', iat: 1760000000, exp: 1760003600 })).toString('base64url')
    return route.fulfill({ headers, json: { access_token: `e30.${claims}.sample` } })
  })
}
