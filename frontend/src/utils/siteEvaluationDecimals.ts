export function hasMoreThanTwoDecimalPlaces(input: string): boolean {
  const fractionalPart = input.split(/[.,]/)[1] ?? ''
  return /[1-9]/.test(fractionalPart.slice(2))
}
