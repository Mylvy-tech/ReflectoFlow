export interface Address {
  street: string
  city: string
  province: string
  postalCode: string
}

type Translate = (key: string, values: Record<string, string>) => string

export function formatAddress(t: Translate, place: Address): string {
  return t('owner.newRequests.address', {
    street: place.street,
    city: place.city,
    province: place.province,
    postalCode: place.postalCode,
  })
}
