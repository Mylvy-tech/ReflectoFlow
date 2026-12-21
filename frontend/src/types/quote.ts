interface QuoteLineItem {
  description: string
  quantity: number
  unit: string
  unitPrice: number
  lineTotal: number
}

export interface QuoteDetails {
  quoteId: number
  materialAmount: number
  labourAmount: number
  subtotal: number
  gstRate: number
  gstAmount: number
  qstRate: number
  qstAmount: number
  totalAmount: number
  labourHours: number
  hourlyRate: number
  status: string
  lineItems?: QuoteLineItem[]
}

export interface QuoteBreakdownData {
  details: QuoteDetails
  lines: { filmType: string; areaSqm: number; pricePerSqm: number; lineTotal: number }[]
}
