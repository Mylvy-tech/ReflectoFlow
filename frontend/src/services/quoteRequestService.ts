import type { FieldError, QuoteRequestPayload, QuoteRequestResponse } from '@/types/quoteRequest'

// The backend address. Change it with VITE_API_URL in a .env.local file if needed.
const API_URL: string = import.meta.env.VITE_API_URL || 'http://localhost:8080'


export class ApiError extends Error {
  kind: string
  fieldErrors: FieldError[]

  constructor(kind: string, fieldErrors: FieldError[] = []) {
    super(kind)
    this.kind = kind
    this.fieldErrors = fieldErrors
  }
}

export async function createQuoteRequest(
  payload: QuoteRequestPayload,
  language: string,
): Promise<QuoteRequestResponse> {
  let response: Response
  try {
    response = await fetch(`${API_URL}/quote-requests`, {
      method: 'POST',
      // Accept-Language: the API writes its messages in this language
      headers: { 'Content-Type': 'application/json', 'Accept-Language': language },
      body: JSON.stringify(payload),
    })
  } catch {
    throw new ApiError('network')
  }

  if (response.ok) {
    return (await response.json()) as QuoteRequestResponse
  }

  if (response.status === 400) {
    const body = await readJson(response)
    throw new ApiError('validation', body?.errors ?? [])
  }

  throw new ApiError('server')
}

async function readJson(response: Response): Promise<{ errors?: FieldError[] } | null> {
  try {
    return (await response.json()) as { errors?: FieldError[] }
  } catch {
    return null
  }
}