export type PageWidth = 'narrow' | 'standard' | 'wide'

export const pageWidthClass: Record<PageWidth, string> = {
  narrow: 'max-w-3xl',
  standard: 'max-w-5xl',
  wide: 'max-w-7xl',
}
