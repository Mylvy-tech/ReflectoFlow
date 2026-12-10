export interface AssignableSubcontractor {
  id: number
  fullName: string
}

export interface SiteEvaluationForm {
  subcontractorId: string
  startsAt: string
}

export type SiteEvaluationField = keyof SiteEvaluationForm
export type SiteEvaluationFieldErrors = Partial<Record<SiteEvaluationField, string>>

export interface SiteEvaluationAssignment {
  subcontractorId: number
  startsAt: string
}

export interface AssignedSiteEvaluation {
  quoteRequestId: string
  quoteRequestStatus: string
  subcontractorId: number
  subcontractorName: string
  startsAt: string
  endsAt: string
}
