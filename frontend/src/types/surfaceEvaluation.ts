export const recommendedFilms = [
  'SOLAR', 'PRIVACY', 'DECORATIVE', 'SECURITY', 'HEAT', 'GLARE', 'UV', 'APPEARANCE',
] as const

export interface AssignedSiteEvaluation {
  type: 'SITE_EVALUATION'
  id: number
  quoteRequestId: string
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

export interface SurfaceInput {
  location: string
  width: number
  height: number
  lengthUnit: 'cm'
  quantity: number
  surfaceType: string
  recommendedFilm: (typeof recommendedFilms)[number]
  materialAmount: number | null
  materialUnit: 'm²'
}
