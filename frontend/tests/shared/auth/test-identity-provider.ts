import { createPrivateKey, createSign, generateKeyPairSync, randomUUID } from 'node:crypto'
import { createServer, type Server } from 'node:http'
import { envOrDefault, requireEnv } from '../utils/env'

const JWKS_PATH = '/.well-known/jwks.json'

const SIGNING_KEY_ENV = 'E2E_SIGNING_KEY'
const SIGNING_KEY_ID_ENV = 'E2E_SIGNING_KEY_ID'

const TOKEN_LIFETIME_SECONDS = 15 * 60

export type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

function jwksPort(): number {
  return Number(envOrDefault('E2E_JWKS_PORT', '4180'))
}

function base64Url(value: string | Buffer): string {
  return Buffer.from(value).toString('base64url')
}

export async function startTestIdentityProvider(): Promise<() => Promise<void>> {
  const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 })
  const keyId = randomUUID()

  process.env[SIGNING_KEY_ENV] = privateKey.export({ type: 'pkcs8', format: 'pem' }).toString()
  process.env[SIGNING_KEY_ID_ENV] = keyId

  const jwks = JSON.stringify({
    keys: [{ ...publicKey.export({ format: 'jwk' }), kid: keyId, alg: 'RS256', use: 'sig' }],
  })

  const server: Server = createServer((request, response) => {
    if (request.url === JWKS_PATH) {
      response.writeHead(200, { 'Content-Type': 'application/json' }).end(jwks)
      return
    }
    response.writeHead(404).end()
  })

  await new Promise<void>((resolve, reject) => {
    server.once('error', reject)
    server.listen(jwksPort(), '0.0.0.0', resolve)
  })

  return () => new Promise<void>((resolve) => server.close(() => resolve()))
}

export function signTestToken(role: Role): string {
  const now = Math.floor(Date.now() / 1000)
  const header = { alg: 'RS256', typ: 'JWT', kid: requireEnv(SIGNING_KEY_ID_ENV) }
  const payload = {
    iss: requireEnv('CLERK_ISSUER'),
    sub: `user_e2e_${role.toLowerCase()}`,
    iat: now,
    exp: now + TOKEN_LIFETIME_SECONDS,
    [envOrDefault('CLERK_ROLE_CLAIM', 'role')]: role,
  }

  const unsigned = `${base64Url(JSON.stringify(header))}.${base64Url(JSON.stringify(payload))}`
  const signature = createSign('RSA-SHA256')
    .update(unsigned)
    .sign(createPrivateKey(requireEnv(SIGNING_KEY_ENV)))

  return `${unsigned}.${base64Url(signature)}`
}
