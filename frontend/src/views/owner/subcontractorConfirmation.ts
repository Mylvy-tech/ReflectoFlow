import type { InjectionKey, ShallowRef } from 'vue'
import type { SavedSubcontractor } from '@/types/subcontractor'

export const subcontractorConfirmationKey: InjectionKey<ShallowRef<SavedSubcontractor | null>> =
  Symbol('subcontractorConfirmation')
