import { startTestIdentityProvider } from './test-identity-provider'

export default async function globalSetup() {
  return startTestIdentityProvider()
}
