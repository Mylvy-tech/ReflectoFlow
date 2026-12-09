import type { SiteEvaluationFieldErrors, SiteEvaluationForm } from '@/types/siteEvaluation'

export function validateSiteEvaluation(form: SiteEvaluationForm, now: Date): SiteEvaluationFieldErrors {
  const errors: SiteEvaluationFieldErrors = {}
  if (!form.subcontractorId) {
    errors.subcontractorId = 'siteEvaluation.subcontractorId.required'
  }
  const startsAt = new Date(form.startsAt)
  if (!form.startsAt || Number.isNaN(startsAt.getTime())) {
    errors.startsAt = 'siteEvaluation.startsAt.required'
  } else if (startsAt.getTime() <= now.getTime()) {
    errors.startsAt = 'siteEvaluation.startsAt.past'
  }
  return errors
}

export function toLocalInputValue(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 16)
}
