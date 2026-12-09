import { useAuth } from '@clerk/vue'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

export function useApi() {
  const { getToken } = useAuth()

  async function request(
    endpoint: string,
    options: RequestInit = {}
  ): Promise<Response> {

    const token = await getToken.value()
    const headers = new Headers(options.headers)

    if (token) {
      headers.set('Authorization', `Bearer ${token}`)
    }

    return fetch(`${API_BASE_URL}${endpoint}`, {
      ...options,
      headers
    })
  }

  return { request }
}