export const ownerPaths = {
  dashboard: '/owner',
  addSubcontractor: '/owner/subcontractors/new',
} as const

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
  },
  en: {
    fullName: 'Full name',
    email: 'Email',
    duplicateEmail: 'This email is already in use or invited.',
    phone: 'Phone number',
    submit: 'Add and invite',
    added: 'Subcontractor added',
    invitationSent: 'Invitation sent',
  },
} as const
