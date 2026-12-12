export interface AssignedWork {
  type: 'SITE_EVALUATION'
  id: number
  clientName: string
  clientPhone: string
  street: string
  city: string
  province: string
  postalCode: string
  startsAt: string
  endsAt: string
  status: 'IN_PROGRESS' | 'COMPLETED'
}

export interface WorkNotification {
  id: number
  kind: 'RESCHEDULED' | 'REASSIGNED'
  siteEvaluationId: number
  street: string
  city: string
  province: string
  postalCode: string
  previousStartsAt: string
  newStartsAt: string | null
  createdAt: string
}
