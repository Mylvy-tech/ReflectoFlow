// What GET /api/tracking/{token} returns. Only public data: no name, email, phone or address.
export interface TrackedRequest {
  quoteRequestId: string
  requestedAt: string
  status: string
  projectType: string
}
