import { gzipSync } from 'node:zlib'

export const BUDGETS = { script: 360_000, style: 52_000 }

export function initialAssets(html) {
  const scripts = [...html.matchAll(/<script[^>]*\bsrc="\/([^"]+\.js)"/g), ...html.matchAll(/<link[^>]*rel="modulepreload"[^>]*href="\/([^"]+\.js)"/g)]
  const styles = [...html.matchAll(/<link[^>]*rel="stylesheet"[^>]*href="\/([^"]+\.css)"/g)]
  return { script: [...new Set(scripts.map((match) => match[1]))], style: [...new Set(styles.map((match) => match[1]))] }
}

export const gzippedSize = (content) => gzipSync(content, { level: 9 }).length

export function bundleSizeProblems(sizes, budgets = BUDGETS) {
  return Object.entries(budgets)
    .filter(([kind, budget]) => (sizes[kind] ?? 0) > budget)
    .map(
      ([kind, budget]) =>
        `the first page load needs ${sizes[kind]} bytes of gzipped ${kind}, over the budget of ${budget}: load the new code lazily (a route or a dynamic import), or raise the budget in scripts/bundle-size.mjs with the reason in docs/decisions.md`,
    )
}
