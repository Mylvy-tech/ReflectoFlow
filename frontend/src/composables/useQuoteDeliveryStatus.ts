import { reactive } from 'vue'
import type { QuoteOutcome } from '@/types/subcontractorWork'

export function useQuoteDeliveryStatus() {
  const sentIds = reactive(new Set<number>())

  function markSent(id: number) {
    sentIds.add(id)
  }

  function deliveryStatus(outcome?: QuoteOutcome, draftId = outcome?.draftQuote?.quoteId) {
    const sent = outcome?.status === 'SENT' || outcome?.sentQuote ||
      (draftId !== undefined && sentIds.has(draftId))
    return sent ? 'subcontractorWork.status.sent' : 'subcontractorWork.status.notSent'
  }

  return { markSent, deliveryStatus }
}
