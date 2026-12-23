// US-18: a Client who must sign in to approve a quote comes back to that quote afterwards.
// Only the app's own Client pages are accepted, so a link cannot send someone to another site.
export function safeReturnPath(value: unknown): string | null {
  if (typeof value !== 'string') return null
  if (value === '/client') return value
  return /^\/client\/[\w/-]+$/.test(value) ? value : null
}
