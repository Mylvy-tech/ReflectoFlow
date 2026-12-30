export const testOwner = {
  role: 'OWNER',
  name: 'Leslie N.',
} as const

export const testSubcontractor = {
  fullName: 'Camille Martin',
  formattedPhone: '514 555-0100',
  phone: '5145550100',
} as const

export const testLinkedSubcontractor = {
  role: 'SUBCONTRACTOR',
  name: 'E2E Sous-traitant lié',
  email: 'e2e-linked-subcontractor@example.com',
  clerkUserId: 'user_rfs72_test_subcontractor',
} as const

// US-18: the signed-in Client. The test API gives this account one verified email per browser,
// so the two browsers can run at the same time without deleting each other's data.
export const testClient = {
  role: 'CLIENT',
  name: 'E2E Client',
  emailFor: (browser: string) => `e2e-client-${browser}@example.com`,
  // US-11: another verified email of the same account, only for the My requests test
  requestsEmailFor: (browser: string) => `e2e-client-requests-${browser}@example.com`,
} as const
