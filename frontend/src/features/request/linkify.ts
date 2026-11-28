export interface Segment {
  text: string
  link: boolean
}

const URL_PATTERN = /(https?:\/\/[^\s<>"]+[^\s<>".,!?、。)）])/u

export function segmentsOf(text: string): Segment[] {
  return text
    .split(URL_PATTERN)
    .map((part, index) => ({ text: part, link: index % 2 === 1 }))
    .filter((segment) => segment.text !== '')
}
