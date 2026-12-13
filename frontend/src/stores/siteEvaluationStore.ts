import { defineStore } from 'pinia'
import type { SiteEvaluationApiService } from '@/services/siteEvaluationApiService'
import type { InstallationDetails, SubmissionPayload, SubmissionResult, SurfaceInput } from '@/types/surfaceEvaluation'

const emptyInstallationInput = () => ({ difficulty: '', hours: '', notes: '' })

export const useSiteEvaluationStore = defineStore('siteEvaluation', {
  state: () => ({
    siteEvaluationId: null as number | null,
    windowMeasurements: [] as SurfaceInput[],
    details: null as InstallationDetails | null,
    installationInput: emptyInstallationInput(),
    fieldErrors: {} as Record<string, string>,
    savedResult: null as { siteEvaluationId: number; result: Exclude<SubmissionResult, { outcome: 'INVALID_DETAILS' }> } | null,
  }),
  getters: {
    correction(state) {
      const installation: Record<string, string> = {}
      const surfaces = new Map<number, Record<string, string>>()
      for (const [path, message] of Object.entries(state.fieldErrors)) {
        if (path === 'windowMeasurements') continue
        const match = /^windowMeasurements\[(\d+)\](?:\.(\w+))?$/.exec(path)
        if (!match) {
          installation[path] = message
          continue
        }

        const row = Number(match[1])
        const fields = surfaces.get(row) ?? {}
        const field = match[2] === 'materialUnit' ? 'materialAmount'
          : match[2] === 'lengthUnit' ? 'width' : match[2] ?? 'width'
        fields[field] ??= message
        surfaces.set(row, fields)
      }
      return { installation, surfaces, missingSurfaces: Boolean(state.fieldErrors.windowMeasurements) }
    },
  },
  actions: {
    start(siteEvaluationId: number) {
      if (this.siteEvaluationId === siteEvaluationId) return
      this.siteEvaluationId = siteEvaluationId
      this.windowMeasurements = []
      this.details = null
      this.installationInput = emptyInstallationInput()
      this.fieldErrors = {}
      this.savedResult = null
    },
    recordSurface(row: number, input: SurfaceInput) {
      this.windowMeasurements[row] = input
      this.fieldErrors = Object.fromEntries(Object.entries(this.fieldErrors)
        .filter(([field]) => field !== 'windowMeasurements' && !field.startsWith(`windowMeasurements[${row}]`)))
    },
    recordDetails(difficulty: string, hours: number, notes: string) {
      this.details = { installationDifficulty: difficulty, expectedWorkHours: hours, siteNotes: notes }
      delete this.fieldErrors.expectedWorkHours
      delete this.fieldErrors.siteNotes
    },
    createPayload(): SubmissionPayload {
      if (!this.details) throw new Error('Installation details are missing')
      return { ...this.details, windowMeasurements: this.windowMeasurements }
    },
    async submit(api: SiteEvaluationApiService) {
      const id = this.siteEvaluationId
      if (id === null) throw new Error('No assigned site evaluation is open')
      const surfaces = this.windowMeasurements
      const result = await api.submit(id, this.createPayload())
      // A response may arrive after sign-out or after another evaluation was opened.
      if (this.siteEvaluationId !== id || this.windowMeasurements !== surfaces) return
      if (result.outcome === 'INVALID_DETAILS') {
        this.fieldErrors = result.fieldErrors
      } else {
        this.$reset()
        this.savedResult = { siteEvaluationId: id, result }
      }
      return result
    },
    discard(siteEvaluationId: number) {
      if (this.siteEvaluationId === siteEvaluationId) this.$reset()
    },
  },
})
