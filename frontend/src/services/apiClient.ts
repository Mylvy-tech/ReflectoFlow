export const API_URL: string = import.meta.env.VITE_API_URL || 'http://localhost:8080'

export const HTTP_STATUS = {
  unauthorized: 401,
  forbidden: 403,
} as const

export const API_ERROR_KIND = {
  network: 'network',
  unauthorized: 'unauthorized',
  server: 'server',
} as const

export type ApiErrorKind = (typeof API_ERROR_KIND)[keyof typeof API_ERROR_KIND]

export class ApiError extends Error {
  kind: ApiErrorKind

  constructor(kind: ApiErrorKind) {
    super(kind)
    this.kind = kind
  }
}
