import { shallowRef } from 'vue'
import type { App } from 'vue'
import { accountSessionKey, type Account } from '../../../../src/auth/accountSession'
import { testClient, testLinkedSubcontractor, testOwner } from '../../../shared/data/accountDetails'
import { testCredentials } from '../../../shared/data/credentials'

export function installTestAccount(app: App) {
  const role = sessionStorage.getItem(testCredentials.roleKey)
  const accounts: Record<string, { account: Account, token: string }> = {
    [testCredentials.ownerRole]: { account: testOwner, token: testCredentials.ownerToken },
    [testCredentials.subcontractorRole]: {
      account: { role: testLinkedSubcontractor.role, name: testLinkedSubcontractor.name },
      token: testCredentials.subcontractorToken,
    },
    [testCredentials.clientRole]: {
      account: { role: testClient.role, name: testClient.name },
      token: testCredentials.clientToken,
    },
  }
  const signedIn = role ? accounts[role] : undefined
  const account = shallowRef<Account | null>(signedIn?.account ?? null)

  app.provide(accountSessionKey, {
    account,
    getToken: async () => (account.value && signedIn ? signedIn.token : null),
    signOut: async () => {
      if (sessionStorage.getItem(testCredentials.failSignOutKey)) {
        sessionStorage.removeItem(testCredentials.failSignOutKey)
        throw new Error('Test sign-out failure')
      }
      account.value = null
      sessionStorage.removeItem(testCredentials.roleKey)
    },
  })
}
