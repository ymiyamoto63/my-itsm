import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { alertsOf } from './codeql-alerts.mjs'

const directory = process.argv[2]
const alerts = readdirSync(directory)
  .filter((name) => name.endsWith('.sarif'))
  .flatMap((name) => alertsOf(JSON.parse(readFileSync(join(directory, name), 'utf8'))))
for (const alert of alerts) console.error(alert)
process.exit(alerts.length > 0 ? 1 : 0)
