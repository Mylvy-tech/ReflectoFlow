import { ref } from 'vue'
import { useApi } from '../services/api'

export type Role = 'OWNER' | 'CLIENT' | 'SUBCONTRACTOR'

interface Account {
  userId: string
  role: Role
}

const account = ref<Account | null>(null)

export function useAccount() {
  const { request } = useApi()

  async function loadAccount(signal?: AbortSignal) {
    account.value = null

    const response = await request('/api/auth/me', { signal })

    if (!response.ok) {
      throw new Error('Failed to load account')
    }

    const current: Account = await response.json()
    if (signal?.aborted) return
    account.value = current
  }

  function clearAccount() {
    account.value = null
  }

  return {
    account,
    loadAccount,
    clearAccount
  }
}
