const escape = (text) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

const labelPattern = (label) =>
  new RegExp(
    label
      .split(/(\([^()]*\))/)
      .filter(Boolean)
      .map((part) => (/^\(.*\)$/.test(part) ? `(?:${escape(part)}|\\{\\w+\\})` : escape(part)))
      .join(''),
  )

export const quotedLabels = (manual) => [...new Set([...manual.matchAll(/「([^」]+)」/g)].map((match) => match[1]))]

export const unknownLabels = (manual, screens) => {
  const haystack = [...screens, manual.replace(/「[^」]+」/g, '')].join('\n')
  return quotedLabels(manual).filter((label) => !labelPattern(label).test(haystack))
}
