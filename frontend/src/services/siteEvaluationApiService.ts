import type { AccountSession } from '@/auth/accountSession'
import { patchJson, requireAccountToken } from '@/services/api'
import { getAssignedSiteEvaluation } from '@/services/subcontractorWorkService'
import type { AssignedWork } from '@/types/subcontractorWork'
import type { SubmissionPayload, SubmissionResult } from '@/types/surfaceEvaluation'

export class SiteEvaluationApiService {
  constructor(private readonly session: AccountSession | null, private readonly language: string) {}

  async open(siteEvaluationId: number): Promise<AssignedWork> {
    const token = await requireAccountToken(this.session)
    return getAssignedSiteEvaluation(siteEvaluationId, token, this.language)
  }

  async submit(siteEvaluationId: number, payload: SubmissionPayload): Promise<SubmissionResult> {
    const token = await requireAccountToken(this.session)
return patchJson<SubmissionResult>(
  `/api/site-evaluations/${siteEvaluationId}`,
  payload,
  this.language,
  token,
)  }
}
