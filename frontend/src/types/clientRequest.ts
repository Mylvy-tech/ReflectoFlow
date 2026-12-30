// US-11: one request of the signed-in Client (GET /api/client/requests)
export interface ClientRequest {
  quoteRequestId: string
  requestedAt: string
  projectType: 'RESIDENTIAL' | 'COMMERCIAL' | 'OFFICE' | 'CONDO_APARTMENT' | 'OTHER'
  status: 'SUBMITTED' | 'UNDER_REVIEW' | 'EVALUATION_SCHEDULED' | 'QUOTED' | 'CANCELLED'
}
