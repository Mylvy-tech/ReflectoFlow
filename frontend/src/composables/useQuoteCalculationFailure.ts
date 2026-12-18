import { computed, type Ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { QuoteOutcome } from '@/types/subcontractorWork'

export interface QuoteCalculationFailureInput {
  outcome?: Pick<QuoteOutcome, 'failureCode' | 'failureDetail'> | null
  fallbackFailureCode?: string | null
  fallbackFailureDetail?: string | null
  defaultMessageKey?: string
}

export function useQuoteCalculationFailure(
  input: Ref<QuoteCalculationFailureInput>,
) {
  const { t, te } = useI18n()

  const failureCode = computed(
    () => input.value.fallbackFailureCode ?? input.value.outcome?.failureCode ?? null,
  )

  const failureDetail = computed(() => {
    const raw = input.value.fallbackFailureDetail ?? input.value.outcome?.failureDetail
    const trimmed = raw?.trim()
    return trimmed ? trimmed : null
  })

  const localizedFilmLabel = computed(() => {
    const film = failureDetail.value
    if (!film) return null

    const key = `surfaceEvaluation.films.${film}`
    return te(key) ? t(key) : film
  })

  const failureMessage = computed(() => {
    switch (failureCode.value) {
      case 'MISSING_FILM_PRICE':
        if (failureDetail.value) {
          return t('surfaceEvaluation.result.missingFilmPriceForFilm', {
            film: localizedFilmLabel.value ?? failureDetail.value,
          })
        }
        return t('surfaceEvaluation.result.missingFilmPrice')

      case 'MISSING_LABOUR_RATE':
        return t('surfaceEvaluation.result.missingLabourRate')

      case 'QUOTE_CALCULATION_FAILED':
        return t('surfaceEvaluation.result.genericCalculationFailure')

      default:
        return t(
          input.value.defaultMessageKey ??
            'surfaceEvaluation.result.genericCalculationFailure',
        )
    }
  })

  return {
    failureCode,
    failureDetail,
    localizedFilmLabel,
    failureMessage,
  }
}