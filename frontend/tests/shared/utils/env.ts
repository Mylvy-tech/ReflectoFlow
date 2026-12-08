import { fileURLToPath } from 'node:url'

try {
  process.loadEnvFile(fileURLToPath(new URL('../../../../.env', import.meta.url)))
} catch {
  // No .env file: the environment must have the values
}

export function requireEnv(name: string): string {
  const value = process.env[name]
  if (!value) {
    throw new Error(`${name} is missing. Put it in the .env file at the repo root, or in the environment.`)
  }
  return value
}

export function envOrDefault(name: string, defaultValue: string): string {
  return process.env[name] || defaultValue
}
