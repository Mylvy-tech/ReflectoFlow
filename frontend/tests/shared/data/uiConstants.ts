export const ownerPaths = {
  dashboard: '/owner',
  addSubcontractor: '/owner/subcontractors/new',
  subcontractorRecord: (id: number) => `/owner/subcontractors/${id}`,
} as const

export const subcontractorSubmitShadow: Record<string, string | RegExp> = {
  chromium: 'none',
  'mobile-safari': /0px 2px 6px/,
}

export const subcontractorFormLabels = {
  fr: {
    heading: 'Ajouter un sous-traitant',
    fullName: 'Nom complet',
    email: 'Courriel',
    duplicateEmail: 'Cette adresse est déjà utilisée ou invitée.',
    phone: 'Téléphone',
    submit: 'Ajouter et inviter',
    switchLanguage: 'Passer à l’anglais',
    added: 'Sous-traitant ajouté',
    invitationSent: 'Invitation envoyée',
    invitationNeedsRetry: 'Invitation à réessayer',
    retryInvitation: 'Réessayer l’invitation',
    sendingInvitation: 'Envoi en cours…',
    retryFailed: 'L’envoi de l’invitation n’a pas pu être confirmé. Réessayez.',
    recordUnavailable: 'La fiche de ce sous-traitant n’est plus disponible.',
    recordPermissionDenied: 'Connectez-vous comme propriétaire pour accéder à cette fiche.',
    viewRecord: 'Voir la fiche',
    backToDashboard: 'Retour au tableau de bord',
  },
  en: {
    heading: 'Add a subcontractor',
    fullName: 'Full name',
    email: 'Email',
    duplicateEmail: 'This email is already in use or invited.',
    phone: 'Phone number',
    submit: 'Add and invite',
    added: 'Subcontractor added',
    invitationSent: 'Invitation sent',
    invitationNeedsRetry: 'Invitation needs a retry',
    retryInvitation: 'Retry invitation',
    sendingInvitation: 'Sending…',
    retryFailed: 'The invitation could not be confirmed. Try again.',
    recordUnavailable: 'This subcontractor record is no longer available.',
    recordPermissionDenied: 'Sign in as the Owner to access this record.',
    viewRecord: 'View record',
    backToDashboard: 'Back to dashboard',
  },
} as const
