export type AccessTokenProvider = () => Promise<string | null>

const signedOut: AccessTokenProvider = async () => null

let provider: AccessTokenProvider = signedOut

export function setAccessTokenProvider(next: AccessTokenProvider): void {
  provider = next
}

export function clearAccessTokenProvider(): void {
  provider = signedOut
}

export function getAccessToken(): Promise<string | null> {
  return provider()
}
