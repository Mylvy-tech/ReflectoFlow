import { enUS, frFR } from '@clerk/localizations'

// The texts of the Clerk sign-in and sign-up boxes, in the language of the page.
// US-11 (AC 2): when the email already has an account, the message asks to sign in
// (Clerk only says that the email exists). Clerk's own "Sign in" link is under the form.
const emailTaken = {
  fr: 'Un compte existe déjà avec ce courriel. Connectez-vous plutôt avec le lien « Se connecter » ci-dessous.',
  en: 'An account already exists with this email. Please sign in instead with the “Sign in” link below.',
}

const newPassword = { fr: 'Créez un mot de passe', en: 'Create a password' }

export function clerkTexts(language: 'fr' | 'en') {
  const texts = language === 'fr' ? frFR : enUS
  return {
    ...texts,
    // Clerk has no French text for this one
    formFieldInputPlaceholder__signUpPassword: newPassword[language],
    unstable__errors: {
      ...texts.unstable__errors,
      form_identifier_exists__email_address: emailTaken[language],
    },
  }
}
