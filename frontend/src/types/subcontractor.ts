export interface SubcontractorContact {
  fullName: string
  email: string
  phone: string
}

export type SubcontractorField = keyof SubcontractorContact
export type SubcontractorFieldErrors = Partial<Record<SubcontractorField, string>>

export interface SavedSubcontractor extends SubcontractorContact {
  id: number
  status: 'ACTIVE'
  invitationStatus: 'PENDING' | 'SENT' | 'FAILED'
  accountLinked: boolean
}
