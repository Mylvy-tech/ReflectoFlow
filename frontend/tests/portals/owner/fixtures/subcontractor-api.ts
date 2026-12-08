import type { APIRequestContext } from '@playwright/test'
import { testSubcontractor } from '../../../shared/data/accountDetails'
import { testCredentials } from '../../../shared/data/credentials'

const ownerHeaders = {
  Authorization: 'Bearer ' + testCredentials.ownerToken,
  'Accept-Language': 'en',
}

export function postSubcontractor(request: APIRequestContext, email: string) {
  return request.post(process.env.REFLECTOFLOW_TEST_API_URL + '/api/subcontractors', {
    headers: ownerHeaders,
    data: { fullName: testSubcontractor.fullName, email, phone: testSubcontractor.phone },
  })
}

export function retrySubcontractorInvitation(request: APIRequestContext, id: number) {
  const path = `/api/subcontractors/${id}/invitation/retry`
  return request.post(process.env.REFLECTOFLOW_TEST_API_URL + path, { headers: ownerHeaders })
}
