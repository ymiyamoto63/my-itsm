import assert from 'node:assert/strict'
import { test } from 'node:test'
import { docReferenceProblems, isLivingDoc, vendoredSkills, wordsOf } from './doc-references.mjs'

const code = wordsOf('class AssistantApiTest {}\nclass RequestDesk { MethodOrderer$Random order; }')
const exists = (path) => ['backend/src/main', 'scripts/check-roadmap.mjs'].includes(path)

test('reports type names and repository paths that the code no longer has', () => {
  assert.deepEqual(
    docReferenceProblems(
      [
        {
          path: '.claude/skills/phase-review/SKILL.md',
          text: 'テスト (`AssistantSyncTest`) に足す\n`AssistantApiTest` と `RequestDesk.open` と `MethodOrderer$Random`\n`scripts/check-snowflake.mjs` と `scripts/check-roadmap.mjs` と `backend/src/main/`',
        },
      ],
      code,
      exists,
    ),
    [
      '.claude/skills/phase-review/SKILL.md:1: `AssistantSyncTest` はコードのどこにも無い',
      '.claude/skills/phase-review/SKILL.md:3: `scripts/check-snowflake.mjs` はリポジトリに無い',
    ],
  )
})

test('leaves placeholders, patterns, outside names, generated files and prose alone', () => {
  assert.deepEqual(
    docReferenceProblems(
      [
        {
          path: 'docs/architecture.md',
          text: '`*PropertyTest` と `@SuppressWarnings` と `docs/db/<グループ>.md` と `floorplan/db.html` と `backend/target/pit-reports/*.xml` と `./mvnw -B verify` と ApiTestOutsideBackticks',
        },
      ],
      code,
      exists,
    ),
    [],
  )
})

test('checks the project docs and own skills but not the history or the vendored skills', () => {
  const vendored = vendoredSkills('| Skill | Source |\n| --- | --- |\n| grilling | mattpocock/skills |\n| domain-modeling | x |')
  assert.deepEqual(vendored, ['grilling', 'domain-modeling'])
  const paths = [
    'README.md',
    'AGENTS.md',
    'CLAUDE.md',
    'docs/architecture.md',
    'docs/db/platform.md',
    'docs/roadmap.md',
    'docs/model-review.md',
    'docs/adr/0001-a.md',
    '.claude/skills/phase-review/SKILL.md',
    '.claude/skills/grilling/SKILL.md',
    'frontend/README.md',
    'docs/openapi.json',
  ]
  assert.deepEqual(
    paths.filter((path) => isLivingDoc(path, vendored)),
    ['README.md', 'AGENTS.md', 'docs/architecture.md', 'docs/db/platform.md', '.claude/skills/phase-review/SKILL.md'],
  )
})
