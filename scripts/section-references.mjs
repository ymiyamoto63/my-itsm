const REFERENCE = /([\w./-]+\.md) ?(?:の ?)?「([^」]+)」/g

export function headingsOf(text) {
  return new Set([...text.matchAll(/^#{1,6} +(.+?) *$/gm)].map((match) => match[1]))
}

export function resolveDoc(name, paths) {
  if (paths.includes(name)) return name
  const candidates = paths.filter((path) => path.endsWith(`/${name}`))
  return candidates.length === 1 ? candidates[0] : null
}

export function sectionReferenceProblems(docs) {
  const paths = docs.map((doc) => doc.path)
  const headings = new Map(docs.map((doc) => [doc.path, headingsOf(doc.text)]))
  const problems = []
  for (const doc of docs) {
    doc.text.split('\n').forEach((line, index) => {
      for (const [, name, section] of line.matchAll(REFERENCE)) {
        const target = resolveDoc(name, paths)
        if (target === null || headings.get(target)?.has(section)) continue
        problems.push(`${doc.path}:${String(index + 1)}: ${target} に見出し「${section}」が無い。今の見出しの名前に直す`)
      }
    })
  }
  return problems
}
