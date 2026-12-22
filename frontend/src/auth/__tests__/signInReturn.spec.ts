import { describe, expect, it } from 'vitest'
import { safeReturnPath } from '../signInReturn'

// US-18: after sign-in a Client goes back to their quote, but a link can never send them elsewhere
describe('safeReturnPath', () => {
  it('accepts a Client page of the app', () => {
    expect(safeReturnPath('/client/quotes/56')).toBe('/client/quotes/56')
  })

  it.each([
    ['another site', 'https://evil.example/client/quotes/1'],
    ['a protocol-relative link', '//evil.example/client/quotes/1'],
    ['an Owner page', '/owner/projects'],
    ['a path with a query', '/client/quotes/1?next=https://evil.example'],
    ['not a string', ['/client/quotes/1']],
  ])('refuses %s', (_label, value) => {
    expect(safeReturnPath(value)).toBeNull()
  })
})
