import type { AccountSession } from '@/auth/accountSession'
import { getJson, patchJson, requireAccountToken } from '@/services/api'
import type { AssignedSiteEvaluation, SubmissionPayload, SubmissionResult } from '@/types/surfaceEvaluation'

export class SiteEvaluationApiService {
  constructor(private readonly session: AccountSession | null, private readonly language: string) {}

  async open(siteEvaluationId: number): Promise<AssignedSiteEvaluation> {
    const token = await requireAccountToken(this.session)
    return getJson(`/api/site-evaluations/${siteEvaluationId}`, this.language, token)
  }

  async submit(siteEvaluationId: number, payload: SubmissionPayload): Promise<SubmissionResult> {
    const token = await requireAccountToken(this.session)
    return patchJson(`/api/site-evaluations/${siteEvaluationId}`, payload, this.language, token)
  }
}
