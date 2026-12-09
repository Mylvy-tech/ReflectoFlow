import { shallowRef } from 'vue'
import type { App } from 'vue'
import { accountSessionKey, type Account } from '../../../../src/auth/accountSession'
import { testOwner } from '../../../shared/data/accountDetails'
import { testCredentials } from '../../../shared/data/credentials'

export function installTestAccount(app: App) {
  const role = sessionStorage.getItem(testCredentials.roleKey)
  const account = shallowRef<Account | null>(
    role === testCredentials.ownerRole ? testOwner : null,
  )

  app.provide(accountSessionKey, {
    account,
    getToken: async () => account.value && testCredentials.ownerToken,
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
