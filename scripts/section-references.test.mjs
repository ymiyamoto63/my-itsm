import assert from 'node:assert/strict'
import { test } from 'node:test'
import { sectionReferenceProblems } from './section-references.mjs'

const agents = { path: 'AGENTS.md', text: '# my-itsm\n\n## 確かめ方\n\n## 進め方\n' }
const decisions = { path: 'docs/decisions.md', text: '# 受け入れ\n\n## セキュリティ\n' }

test('accepts references to headings that exist, with or without の', () => {
  const skill = { path: '.claude/skills/a/SKILL.md', text: 'AGENTS.md「進め方」と docs/decisions.md の「セキュリティ」' }
  assert.deepEqual(sectionReferenceProblems([agents, decisions, skill]), [])
})

test('finds a reference to a heading that was renamed', () => {
  const skill = { path: '.claude/skills/a/SKILL.md', text: 'x\nAGENTS.md「コミット前に必ず通すこと」を通す。decisions.md の「性能」' }
  assert.deepEqual(sectionReferenceProblems([agents, decisions, skill]), [
    '.claude/skills/a/SKILL.md:2: AGENTS.md に見出し「コミット前に必ず通すこと」が無い。今の見出しの名前に直す',
    '.claude/skills/a/SKILL.md:2: docs/decisions.md に見出し「性能」が無い。今の見出しの名前に直す',
  ])
})

test('skips a file name that names no single document', () => {
  const readmes = [{ path: 'docs/a/README.md', text: '' }, { path: 'docs/b/README.md', text: '' }]
  const doc = { path: 'docs/c.md', text: 'README.md「どこか」' }
  assert.deepEqual(sectionReferenceProblems([...readmes, doc]), [])
})
