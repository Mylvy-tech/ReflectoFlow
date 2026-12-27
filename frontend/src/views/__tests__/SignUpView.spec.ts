import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, expect, it, vi } from 'vitest'
import SignInView from '../SignInView.vue'
import SignUpView from '../SignUpView.vue'

// Clerk's boxes are replaced: these tests check what our pages ask Clerk to do
vi.mock('@clerk/vue', () => ({
  SignIn: { name: 'SignIn', props: ['signUpUrl', 'forceRedirectUrl', 'signUpForceRedirectUrl'], template: '<div />' },
  SignUp: { name: 'SignUp', props: ['signInUrl', 'forceRedirectUrl', 'initialValues'], template: '<div />' },
}))

afterEach(() => window.history.replaceState(null, ''))

async function mountAt(view: typeof SignUpView | typeof SignInView, path: string) {
  const page = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/sign-up', component: page }, { path: '/sign-in', component: page }],
  })
  await router.push(path)
  return mount(view, { global: { plugins: [router] } })
}

// AC 1. Fails if a new Client does not arrive on My requests
it('opens My requests after the sign-up', async () => {
  const page = await mountAt(SignUpView, '/sign-up')

  expect(page.getComponent({ name: 'SignUp' }).props('forceRedirectUrl')).toBe('/start?redirect=%2Fclient%2Frequests')
})

// AC 2. Fails if "Sign in" under the form does not open our sign-in page
it('offers to sign in to someone who already has an account', async () => {
  const page = await mountAt(SignUpView, '/sign-up')

  expect(page.getComponent({ name: 'SignUp' }).props('signInUrl')).toBe('/sign-in?redirect=%2Fclient%2Frequests')
})

// Fails if the email of the request is not already in the form
it('fills in the email of the quote request', async () => {
  window.history.replaceState({ email: 'lea@example.com' }, '')

  const page = await mountAt(SignUpView, '/sign-up')

  expect(page.getComponent({ name: 'SignUp' }).props('initialValues')).toEqual({ emailAddress: 'lea@example.com' })
})

// US-18: a guest who wants to approve a quote has no account yet.
// Fails if creating one loses the quote, or if a link can send them to another site.
it('comes back to the quote after creating the account, and never goes to another site', async () => {
  const signIn = await mountAt(SignInView, '/sign-in?redirect=/client/quotes/56')
  expect(signIn.getComponent({ name: 'SignIn' }).props('signUpUrl')).toBe('/sign-up?redirect=%2Fclient%2Fquotes%2F56')

  const signUp = await mountAt(SignUpView, '/sign-up?redirect=/client/quotes/56')
  expect(signUp.getComponent({ name: 'SignUp' }).props('forceRedirectUrl')).toBe('/start?redirect=%2Fclient%2Fquotes%2F56')

  const attack = await mountAt(SignUpView, '/sign-up?redirect=https://evil.example')
  expect(attack.getComponent({ name: 'SignUp' }).props('forceRedirectUrl')).toBe('/start?redirect=%2Fclient%2Frequests')
})
