const API_URL: string = import.meta.env.VITE_API_URL || 'http://localhost:8080'

interface FieldError {
  field: string
  message: string
  code?: string
}

export class ApiError extends Error {
  constructor(
    readonly kind: 'network' | 'validation' | 'permission' | 'server',
    readonly fieldErrors: FieldError[] = [],
  ) {
    super(kind)
  }
}

export async function postJson<ResponseBody>(
  path: string,
  payload: unknown,
  language: string,
  token?: string,
): Promise<ResponseBody> {
  let response: Response
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    'Accept-Language': language,
  }
  if (token) headers.Authorization = 'Bearer ' + token
  try {
    response = await fetch(API_URL + path, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
    })
  } catch {
    throw new ApiError('network')
  }

  if (response.ok) return (await response.json()) as ResponseBody
  if (response.status === 400) throw await validationError(response)
  if (response.status === 409) {
    const conflict = await validationError(response)
    if (conflict.fieldErrors.length) throw conflict
  }
  if (token && (response.status === 401 || response.status === 403)) throw new ApiError('permission')
  throw new ApiError('server')
}

async function validationError(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as { errors?: FieldError[] } | null
    return new ApiError('validation', Array.isArray(body?.errors) ? body.errors : [])
  } catch {
    return new ApiError('validation')
  }
}
