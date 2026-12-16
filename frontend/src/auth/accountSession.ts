import type { InjectionKey, Ref } from 'vue'

export interface Account {
  role: 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'
  name: string
}

export interface AccountSession {
  account: Readonly<Ref<Account | null>>
  getToken: () => Promise<string | null>
  signOut: () => Promise<void>
  ensureLinked?: (retry?: boolean) => Promise<void>
}

export const accountSessionKey: InjectionKey<AccountSession> = Symbol('accountSession')
