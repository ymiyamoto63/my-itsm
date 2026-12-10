import assert from 'node:assert/strict'
import { test } from 'node:test'
import { bundleSizeProblems, initialAssets } from './bundle-size.mjs'

test('the first page load is the entry script, its preloaded chunks and the style sheets', () => {
  const html = `<script type="module" crossorigin src="/assets/index-a.js"></script>
    <link rel="modulepreload" crossorigin href="/assets/vendor-b.js">
    <link rel="stylesheet" crossorigin href="/assets/index-c.css">
    <link rel="icon" href="/favicon.svg">`

  assert.deepEqual(initialAssets(html), {
    script: ['assets/index-a.js', 'assets/vendor-b.js'],
    style: ['assets/index-c.css'],
  })
})

test('a size over its budget is a problem and a size at the budget is not', () => {
  assert.deepEqual(bundleSizeProblems({ script: 100, style: 10 }, { script: 100, style: 10 }), [])
  const problems = bundleSizeProblems({ script: 101, style: 10 }, { script: 100, style: 10 })
  assert.equal(problems.length, 1)
  assert.match(problems[0], /101 bytes of gzipped script, over the budget of 100/)
})
