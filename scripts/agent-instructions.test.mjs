import assert from 'node:assert/strict'
import { test } from 'node:test'
import { MAX_BYTES, agentInstructionsProblems } from './agent-instructions.mjs'

test('accepts the rules in AGENTS.md and a CLAUDE.md that only imports it', () => {
  assert.deepEqual(agentInstructionsProblems({ agents: '# rules\n', claude: '@AGENTS.md\n' }), [])
  assert.deepEqual(agentInstructionsProblems({ agents: '# rules\n', claude: null }), [])
})

test('rejects rules written in CLAUDE.md, which other tools do not read', () => {
  assert.deepEqual(agentInstructionsProblems({ agents: '# rules\n', claude: '@AGENTS.md\n\n- a rule only one tool sees\n' }), [
    'CLAUDE.md は @AGENTS.md の 1 行だけにする (ルールは AGENTS.md に書く。CLAUDE.md に書くとほかのツールから見えない)',
  ])
})

test('rejects a missing or empty AGENTS.md', () => {
  assert.deepEqual(agentInstructionsProblems({ agents: null, claude: '@AGENTS.md' }), [
    'AGENTS.md がない (開発のルールは複数の AI のコーディングエージェントが読む AGENTS.md に置く)',
  ])
  assert.deepEqual(agentInstructionsProblems({ agents: ' \n', claude: '@AGENTS.md' }).length, 1)
})

test('rejects an AGENTS.md that grows past the size limit', () => {
  assert.deepEqual(agentInstructionsProblems({ agents: 'a'.repeat(MAX_BYTES), claude: '@AGENTS.md' }), [])
  assert.deepEqual(agentInstructionsProblems({ agents: 'あ'.repeat(MAX_BYTES / 3 + 1), claude: '@AGENTS.md' }), [
    `AGENTS.md is ${MAX_BYTES + 3} bytes, over the limit of ${MAX_BYTES}: move each rule that a check can enforce into that check (with how to fix it in the failure message) and delete it here`,
  ])
})
