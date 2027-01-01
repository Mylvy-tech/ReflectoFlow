import { useAuth } from '@clerk/vue'
import type { AccountSession } from '@/auth/accountSession'

const API_URL: string = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export function useApi() {
  const { getToken } = useAuth()

  async function request(path: string, options: RequestInit = {}): Promise<Response> {
    const token = await getToken.value()
    const headers = new Headers(options.headers)
    if (token) headers.set('Authorization', 'Bearer ' + token)
    return fetch(API_URL + path, { ...options, headers })
  }

  return { request }
}

interface FieldError {
  field: string
  message: string
  code?: string
}

interface ErrorBody {
  code?: unknown
  errors?: unknown
}

export class ApiError extends Error {
  constructor(
    readonly kind:
      | 'network'
      | 'validation'
      | 'permission'
      | 'not-found'
      | 'invalid'
      | 'expired'
      | 'server',
    readonly fieldErrors: FieldError[] = [],
    readonly code?: string,
  ) {
    super(kind)
  }
}

export async function requireAccountToken(session: AccountSession | null): Promise<string> {
  const token = await session?.getToken()
  if (!token) throw new ApiError('permission')
  return token
}

export function postJson<ResponseBody>(
  path: string,
  payload: unknown,
  language: string,
  token?: string,
): Promise<ResponseBody> {
  return requestJson<ResponseBody>(path, language, token, {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export function putJson<ResponseBody>(
  path: string,
  payload: unknown,
  language: string,
  token: string,
): Promise<ResponseBody> {
  return requestJson<ResponseBody>(path, language, token, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })
}

export function getJson<ResponseBody>(
  path: string,
  language: string,
  token: string,
): Promise<ResponseBody> {
  return requestJson<ResponseBody>(path, language, token, { method: 'GET', cache: 'no-store' })
}

export function deleteJson(path: string, language: string, token: string): Promise<void> {
  return requestJson<void>(path, language, token, { method: 'DELETE' })
}

export function getPublicJson<ResponseBody>(
  path: string,
  language: string,
): Promise<ResponseBody> {
  return requestJson<ResponseBody>(path, language, undefined, { method: 'GET', cache: 'no-store' })
}

export function patchJson<ResponseBody>(
  path: string,
  payload: unknown,
  language: string,
  token: string,
): Promise<ResponseBody> {
  return requestJson<ResponseBody>(path, language, token, {
    method: 'PATCH',
    body: JSON.stringify(payload),
  })
}

async function requestJson<ResponseBody>(
  path: string,
  language: string,
  token: string | undefined,
  request: RequestInit,
): Promise<ResponseBody> {
  let response: Response
  const headers: Record<string, string> = { 'Accept-Language': language }
  if (request.body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token
  try {
    response = await fetch(API_URL + path, { ...request, headers })
  } catch {
    throw new ApiError('network')
  }

  if (response.status === 204) return undefined as ResponseBody
  if (response.ok) return (await response.json()) as ResponseBody
  if (response.status === 400) throw await validationError(response)
  if (response.status === 409) {
    const conflict = await validationError(response)
    if (conflict.fieldErrors.length) throw conflict
    // US-18: a conflict without fields (the quote was already answered) keeps its code
    throw new ApiError('server', [], conflict.code)
  }
  // US-18: the quote expired
  if (response.status === 410) throw new ApiError('expired')
  if (token && (response.status === 401 || response.status === 403)) {
    throw new ApiError('permission')
  }
  if (response.status === 404) throw new ApiError('not-found')
  const body = response.status === 503 ? await readErrorBody(response) : null
  throw new ApiError('server', [], typeof body?.code === 'string' ? body.code : undefined)
}

async function readErrorBody(response: Response): Promise<ErrorBody | null> {
  try {
    return (await response.json()) as ErrorBody | null
  } catch {
    return null
  }
}

async function validationError(response: Response): Promise<ApiError> {
  const body = await readErrorBody(response)
  const entries = Array.isArray(body?.errors) ? body.errors : []
  const errors = entries.flatMap((entry) => {
    if (!entry || typeof entry !== 'object') return []
    if (!('field' in entry) || typeof entry.field !== 'string') return []
    if (!('message' in entry) || typeof entry.message !== 'string') return []

    const code = 'code' in entry && typeof entry.code === 'string' ? entry.code : undefined
    return [{ field: entry.field, message: entry.message, code }]
  })
  return new ApiError('validation', errors, typeof body?.code === 'string' ? body.code : undefined)
}
