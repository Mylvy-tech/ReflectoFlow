import type { useClerk } from '@clerk/vue'

declare global {
  interface Window {
    Clerk?: NonNullable<ReturnType<typeof useClerk>['value']>
  }
}
