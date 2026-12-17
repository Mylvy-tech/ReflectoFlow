export function hasMoreThanTwoDecimalPlaces(input: string): boolean {
  const fractionalPart = input.split(/[.,]/)[1] ?? ''
  return /[1-9]/.test(fractionalPart.slice(2))
}

export function isValidDecimalNumber(input: string): boolean {
  return /^(?:\d+(?:\.\d*)?|\.\d+)$/.test(input)
}
