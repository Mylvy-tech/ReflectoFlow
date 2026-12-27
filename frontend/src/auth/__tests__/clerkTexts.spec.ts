import { expect, it } from 'vitest'
import { clerkTexts } from '../clerkTexts'

// US-11 (AC 2): fails if someone whose email already has an account is not told to sign in,
// or if replacing this message removes Clerk's other messages
it.each([
  ['fr', /compte existe déjà.*Connectez-vous/],
  ['en', /account already exists.*sign in/],
] as const)('asks to sign in when the email already has an account (%s)', (language, message) => {
  const texts = clerkTexts(language)

  expect(texts.unstable__errors.form_identifier_exists__email_address).toMatch(message)
  expect(texts.signIn?.start?.title).toBeTruthy()
  expect(Object.keys(texts.unstable__errors).length).toBeGreaterThan(5)
})
