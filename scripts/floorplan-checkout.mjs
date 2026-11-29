import { execFileSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const FLOORPLAN_REPOSITORY = 'https://github.com/haydenschmitty/floorplan'
const FLOORPLAN_COMMIT = '94f81b463b7617e06d873ac71323ce71644c8399'

export function floorplanSkill() {
  const checkout = process.env.FLOORPLAN_HOME ?? join(tmpdir(), `floorplan-${FLOORPLAN_COMMIT}`)
  if (!existsSync(join(checkout, '.git'))) {
    execFileSync('git', ['init', '--quiet', checkout])
    execFileSync('git', ['-C', checkout, 'fetch', '--quiet', '--depth', '1', FLOORPLAN_REPOSITORY, FLOORPLAN_COMMIT])
    execFileSync('git', ['-C', checkout, 'checkout', '--quiet', 'FETCH_HEAD'])
  }
  return join(checkout, 'skills', 'floorplan')
}
