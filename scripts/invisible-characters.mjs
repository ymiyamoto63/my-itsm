const INVISIBLE = /[\u200B-\u200F\u2028\u2029\u202A-\u202E\u2060-\u2064\uFEFF]/g

export function invisibleCharacters(path, source) {
  const found = []
  source.split('\n').forEach((line, index) => {
    for (const match of line.matchAll(INVISIBLE)) {
      const code = match[0].codePointAt(0).toString(16).toUpperCase().padStart(4, '0')
      found.push(`${path}:${String(index + 1)}: U+${code} is invisible; build it from its code instead (String.fromCodePoint(0x${code}) or (char) 0x${code}); the formatter turns \\u escapes back into the character`)
    }
  })
  return found
}
