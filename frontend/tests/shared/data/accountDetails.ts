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
