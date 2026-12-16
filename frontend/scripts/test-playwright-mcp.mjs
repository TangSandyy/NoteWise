import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { createRequire } from 'node:module'
import { createInterface } from 'node:readline'
import { fileURLToPath } from 'node:url'
import { apiUrl, frontendUrl, keycloakUrl, uploadCases } from '../e2e/document-upload-cases.mjs'

const require = createRequire(import.meta.url)
const casesModule = fileURLToPath(new URL('../e2e/document-upload-cases.mjs', import.meta.url))
const server = spawn(process.execPath, [
  require.resolve('@playwright/test/cli'), 'mcp', '--headless', '--isolated', '--browser', 'chromium',
  '--init-page', casesModule,
  '--allowed-origins', [frontendUrl, apiUrl, keycloakUrl].join(';'),
  '--redact-url-params', 'code,state,session_state', '--no-webmcp'
], { cwd: new URL('../', import.meta.url), stdio: ['pipe', 'pipe', 'inherit'] })

const serverClosed = once(server, 'close')
const lines = createInterface({ input: server.stdout })[Symbol.asyncIterator]()
let nextId = 0

async function request(method, params = {}) {
  const id = ++nextId
  server.stdin.write(`${JSON.stringify({ jsonrpc: '2.0', id, method, params })}\n`)
  const deadline = setTimeout(() => server.kill(), 60_000)

  try {
    for (let line = await lines.next(); !line.done; line = await lines.next()) {
      const message = JSON.parse(line.value)
      if (message.id !== id) continue
      if (message.error) throw new Error(`${method}: ${message.error.message}`)
      return message.result
    }
    throw new Error(`Playwright MCP stopped responding to ${method}`)
  } finally {
    clearTimeout(deadline)
  }
}

async function callTool(name, args = {}) {
  const result = await request('tools/call', { name, arguments: args })
  const text = result.content.filter(item => item.type === 'text').map(item => item.text).join('\n')
  const output = text.split('\n### Ran Playwright code')[0].trim()
  if (result.isError || output.startsWith('### Error')) throw new Error(output || `${name} failed`)
  return output
}

try {
  const { serverInfo } = await request('initialize', {
    protocolVersion: '2025-03-26',
    capabilities: {},
    clientInfo: { name: 'NoteWise upload tests', version: '1.0.0' }
  })
  server.stdin.write(`${JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized' })}\n`)
  console.log(`Playwright MCP ${serverInfo.version}`)

  for (const [key, { title }] of Object.entries(uploadCases)) {
    try {
      // Run the same case as Playwright Test inside the MCP server's browser.
      await callTool('browser_run_code_unsafe', { code: `async (page) => {
        await page.runNoteWiseUploadCase(${JSON.stringify(key)})
      }` })
      console.log(`PASS ${title}`)
    } catch (error) {
      console.error(`FAIL ${title}\n${error.message}`)
      process.exitCode = 1
    }
    await callTool('browser_close')
  }
} catch (error) {
  console.error(error.message)
  process.exitCode = 1
} finally {
  server.stdin.end()
  const deadline = setTimeout(() => server.kill(), 3_000)
  await serverClosed.finally(() => clearTimeout(deadline))
}
