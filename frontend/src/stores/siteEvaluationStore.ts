import { defineStore } from 'pinia'
import type { SurfaceInput } from '@/types/surfaceEvaluation'

export const useSiteEvaluationStore = defineStore('siteEvaluation', {
  state: () => ({
    siteEvaluationId: null as number | null,
    windowMeasurements: [] as SurfaceInput[],
  }),
  actions: {
    start(siteEvaluationId: number) {
      if (this.siteEvaluationId === siteEvaluationId) return
      this.siteEvaluationId = siteEvaluationId
      this.windowMeasurements = []
    },
    recordSurface(row: number, input: SurfaceInput) {
      this.windowMeasurements[row] = input
    },
    discard(siteEvaluationId: number) {
      if (this.siteEvaluationId === siteEvaluationId) this.$reset()
    },
  },
})
