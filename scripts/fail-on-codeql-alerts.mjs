import { readFileSync } from 'node:fs'
import { alertsOf } from './codeql-alerts.mjs'

const alerts = alertsOf(JSON.parse(readFileSync(0, 'utf8')), process.argv[2])
for (const alert of alerts) console.error(alert)
process.exit(alerts.length > 0 ? 1 : 0)
